(function(){
  // Page de direct d'une chaîne, rappelé chaque seconde par le jeu (TntVue). Rend {c: [x, y] à cliquer, m: ce qui manque}.
  var CH = __CHAINE__, s = window.__tnt || (window.__tnt = {n: 0, refus: 0, lu: 0, clics: 0}); s.n++;
  function texte(e){ return (e.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase(); }
  function grand(){ // le plus grand lecteur visible à l'écran
    var g = null, ga = 0;
    document.querySelectorAll('[class*="player" i],[id*="player" i],[data-testid*="player" i]').forEach(function(e){
      var r = e.getBoundingClientRect(), a = r.width * r.height; if (r.top < innerHeight / 2 && r.height < innerHeight * 1.1 && r.height > 150 && a > ga) { g = e; ga = a; } });
    return g;
  }
  function visible(e){ var r = e.getBoundingClientRect(); return r.width > 4 && r.height > 4; }
  // Cookies : le refus, jamais l'accord ni une offre payante
  if (CH.r && s.refus < 4) { // là où refuser empêche de regarder, le choix reste au joueur
    var els = document.querySelectorAll('button,a,span,[role=button]');
    for (var i = 0; i < els.length; i++) {
      var t = texte(els[i]);
      if (t.length < 40 && /^(continuer sans accepter|tout refuser|refuser et (fermer|continuer)|je refuse|refuser)\b/.test(t) && !/€|pay|abonn/.test(t) && visible(els[i])) { els[i].click(); s.refus++; return; }
    }
  }
  var best = null, area = 0;
  document.querySelectorAll('video').forEach(function(v){ var a = v.offsetWidth * v.offsetHeight; if (a >= area) { best = v; area = a; } });
  var joue = best && !best.paused && best.videoWidth > 0 && best.readyState > 2;
  var f = null, fa = 0;
  if (!joue) document.querySelectorAll('iframe[src*="dailymotion.com/player"],iframe[src*="youtube.com/embed"],iframe[src*="player.tf1.fr"]').forEach(function(e){ var a = e.offsetWidth * e.offsetHeight; if (a > fa) { f = e; fa = a; } });
  var cible = joue ? best : f;
  s.lu = cible ? s.lu + 1 : 0;
  var st = document.getElementById('__tnt_plein');
  document.querySelectorAll('[data-tnt]').forEach(function(e){ if (e !== cible) e.removeAttribute('data-tnt'); });
  if (s.lu < 3) { if (st) st.remove(); }
  else {
    cible.setAttribute('data-tnt', '1');
    if (!st) { st = document.createElement('style'); st.id = '__tnt_plein'; (document.head || document.documentElement).appendChild(st); }
    st.textContent = 'html,body{overflow:hidden!important;background:#000!important}body *{visibility:hidden!important;transform:none!important;filter:none!important;contain:none!important;will-change:auto!important;backdrop-filter:none!important;perspective:none!important}'
      + '[data-tnt]{visibility:visible!important;position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;z-index:2147483647!important;object-fit:contain!important;background:#000!important;margin:0!important;border:0!important}';
  }
  var corps = (document.body || {}).innerText || '';
  // Un bandeau de cookies attend une réponse, ou l'éditeur demande un compte
  var choix = false;
  if (!joue) document.querySelectorAll('button,a,[role=button]').forEach(function(e){ if (/^(tout accepter|accepter( et .*| & .*)?|oui, j.accepte|refuser et payer.*)$/.test(texte(e).slice(0, 60)) && visible(e)) choix = true; });
  var compte = !joue && !choix && (/connecte[rz]?[- ]vous|connectez vous|cr[ée]ez (un|votre) compte/i.test(corps) || CH.k && s.n >= 8 && /se connecter|s.identifier|cr[ée]er (un|mon) compte/i.test(corps));
  // Bandeau : le numéro et le nom en arrivant, puis ce qui manque s'il manque quelque chose
  var o = document.getElementById('__tnt_ban');
  if (!o) {
    o = document.createElement('div'); o.id = '__tnt_ban';
    o.style.cssText = 'position:fixed;left:4%;bottom:7%;z-index:2147483647;display:flex;align-items:center;gap:26px;padding:20px 36px;border-radius:20px;background:rgba(10,12,18,.86);color:#fff;font:600 38px Segoe UI,Arial,sans-serif;pointer-events:none;transition:opacity .5s;visibility:visible';
    var num = document.createElement('b'), txt = document.createElement('span'); num.style.fontSize = '60px'; num.textContent = CH.n; o.appendChild(num); o.appendChild(txt);
    document.documentElement.appendChild(o);
  }
  var note = s.n < 4 ? '' : choix ? 'Choix des cookies : prends la télécommande, touche ⌨' : compte ? 'Connecte-toi à ' + (CH.s || 'la chaîne') + ' : prends la télécommande, touche ⌨' : '';
  o.lastChild.textContent = CH.t + (note ? '  ·  ' + note : '');
  if (note) { o.style.bottom = 'auto'; o.style.top = '1.5%'; o.style.fontSize = '30px'; o.style.padding = '10px 28px'; } // en haut : les boutons du site restent visibles
  o.style.opacity = s.n < 7 || note ? 1 : 0;
  var c = null;
  if (!joue && !CH.j && !compte && !choix && s.clics < 3 && (f ? s.lu == 6 || s.lu == 24 || s.lu == 45 : s.n == 6 || s.n == 18 || s.n == 34)) {
    var p = cible || (best && visible(best) ? best : grand());
    if (p && visible(p)) { var r = p.getBoundingClientRect(); c = [Math.round(r.left + r.width / 2), Math.round(r.top + r.height / 2)]; }
  }
  if (c) s.clics++;
  return JSON.stringify({c: c, m: s.n < 4 ? '' : choix ? 'choix' : compte ? 'compte' : ''});
})();
