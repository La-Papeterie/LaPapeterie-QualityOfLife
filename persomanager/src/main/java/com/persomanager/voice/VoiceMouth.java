package com.persomanager.voice;

import com.persomanager.PersoManager;
import com.persomanager.client.MouthState;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;

/**
 * Chargé par Simple Voice Chat seulement s'il est installé (sinon cette classe n'est jamais lue) :
 * le volume de chaque voix entendue, et de la sienne, fait bouger la bouche du personnage.
 */
public class VoiceMouth implements VoicechatPlugin {
    @Override
    public String getPluginId() { return PersoManager.MODID; }

    @Override
    public void registerEvents(EventRegistration reg) {
        reg.registerEvent(ClientReceiveSoundEvent.EntitySound.class, e -> MouthState.push(e.getEntityId(), e.getRawAudio()));
        reg.registerEvent(ClientReceiveSoundEvent.StaticSound.class, e -> MouthState.push(e.getId(), e.getRawAudio()));
        reg.registerEvent(ClientSoundEvent.class, e -> MouthState.pushLocal(e.getRawAudio()));
    }
}
