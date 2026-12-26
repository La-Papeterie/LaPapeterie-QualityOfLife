package com.minephone.lumi;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recherche sur le vrai Internet, seulement quand le joueur dit « recherche sur Internet ». Wikipédia, puis les extraits de DuckDuckGo. */
public final class Recherche {
    public record Page(String site, String titre, String texte) {}

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NORMAL).build();

    /** Pas de réponse sûre : mieux vaut le dire que lire une phrase à côté. */
    static final String FLOU = "J'ai trouvé des pages, mais pas de réponse sûre. Dis : montre-moi les résultats, pour les ouvrir dans Chrome.";

    private Recherche() {}

    private static String code(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    /** Page de résultats, à ouvrir dans Chrome. */
    public static String adresse(String q) { return "https://www.google.com/search?hl=fr&q=" + code(q); }

    private static String lis(String url) throws Exception {
        HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(7)).header("User-Agent", "Mozilla/5.0 (compatible; Lumi)").header("Accept-Language", "fr").build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (r.statusCode() != 200) throw new java.io.IOException("HTTP " + r.statusCode());
        return r.body();
    }

    /** Pages trouvées, vide si rien. Lève une erreur seulement si aucun des deux sites ne répond. */
    public static List<Page> cherche(String q) throws Exception {
        List<Page> l = new ArrayList<>();
        Exception e1 = null;
        try {
            l.addAll(wikipedia(lis("https://fr.wikipedia.org/w/api.php?action=query&generator=search&gsrlimit=3&prop=extracts&exintro=1&explaintext=1&exlimit=3&format=json&gsrsearch=" + code(q))));
        } catch (Exception e) {
            e1 = e;
        }
        try {
            l.addAll(duckduckgo(lis("https://html.duckduckgo.com/html/?kl=fr-fr&q=" + code(q))));
        } catch (Exception e) {
            if (e1 != null) throw e;
        }
        return l;
    }

    static List<Page> wikipedia(String json) {
        List<JsonObject> p = new ArrayList<>();
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        if (!o.has("query")) return List.of();
        o.getAsJsonObject("query").getAsJsonObject("pages").entrySet().forEach(e -> p.add(e.getValue().getAsJsonObject()));
        p.sort(Comparator.comparingInt(x -> x.get("index").getAsInt()));
        List<Page> l = new ArrayList<>();
        for (JsonObject x : p) {
            String t = propre(x.has("extract") ? x.get("extract").getAsString() : "");
            if (!t.isEmpty()) l.add(new Page("Wikipédia", x.get("title").getAsString(), t));
        }
        return l;
    }

    private static final Pattern RESULTAT = Pattern.compile("class=\"result__a\"[^>]*>(.*?)</a>.*?class=\"result__snippet\"[^>]*href=\"([^\"]*)\"[^>]*>(.*?)</a>", Pattern.DOTALL);

    static List<Page> duckduckgo(String html) {
        List<Page> l = new ArrayList<>();
        Matcher m = RESULTAT.matcher(html);
        while (m.find() && l.size() < 5) {
            Matcher h = Pattern.compile("(?:uddg=https?%3A%2F%2F|https?://)(?:www\\.)?([^%/&]+)").matcher(m.group(2));
            String t = propre(texte(m.group(3)));
            if (!t.isEmpty() && !m.group(2).contains("y.js")) l.add(new Page(h.find() ? h.group(1) : "", texte(m.group(1)), t));
        }
        return l;
    }

    private static String texte(String html) {
        return html.replaceAll("<[^>]+>", "").replace("&#x27;", "'").replace("&#39;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replace("&amp;", "&").strip();
    }

    /** Sans phonétique, notes ni parenthèses vides : ce texte sera lu à voix haute. */
    static String propre(String s) {
        return s.replaceAll("\\[[^\\]]*\\]", "").replaceAll("\\((?:[^()]*(?:prononc|en anglais|en latin|API|/)[^()]*)?\\)", "").replaceAll("[\\u200b\\u00ad]", "").replaceAll("\\s+", " ").replace(" ,", ",").replace(" .", ".").strip();
    }

    /** Réponse sans IA : le meilleur extrait de la meilleure page. */
    public static String reponse(String q, List<Page> pages) {
        if (pages.isEmpty()) return "Je n'ai rien trouvé sur Internet pour « " + q + " ».";
        Page mieux = pages.get(0);
        double note = -1;
        var racines = Savoir.racines(q);
        for (int i = 0; i < pages.size(); i++) {
            var m = Savoir.racines(pages.get(i).titre + " " + pages.get(i).texte);
            double n = racines.stream().filter(m::contains).count() - i * .3;
            if (n > note) {
                note = n;
                mieux = pages.get(i);
            }
        }
        // Ni « qui est » (la définition ne donne pas le nom), ni un texte qui ne contient pas les mots de la question
        if (racines.isEmpty() || note < racines.size() * .7 || q.toLowerCase().matches("(comment|qui (est|a|sont)) .*") && mieux.site.equals("Wikipédia") && !Savoir.plat(mieux.titre).equals(Savoir.plat(q).replaceFirst("^qui (est|sont) ", ""))) return FLOU;
        String r = Savoir.extrait(q, mieux.texte, 230);
        return (mieux.site.isEmpty() ? "" : "D'après " + mieux.site + " : ") + r;
    }

    /** Extraits à donner à l'IA, en {@code max} lettres. */
    public static String contexte(List<Page> pages, int max) {
        StringBuilder b = new StringBuilder();
        for (Page p : pages) {
            String t = p.texte.length() > 700 ? p.texte.substring(0, 700) + "…" : p.texte;
            if (b.length() + t.length() > max) break;
            b.append("- ").append(p.titre).append(" (").append(p.site).append(") : ").append(t).append('\n');
        }
        return b.toString();
    }
}
