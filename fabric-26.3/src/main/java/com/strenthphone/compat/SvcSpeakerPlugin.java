package com.strenthphone.compat;

import com.strenthphone.StrenthphoneClient;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientVoicechatConnectionEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MergeClientSoundEvent;

public final class SvcSpeakerPlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return "strenthphone";
    }

    @Override
    public void initialize(VoicechatApi api) {
        StrenthphoneClient.LOGGER.info("Simple Voice Chat speakerphone bridge initialized");
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(ClientVoicechatConnectionEvent.class, this::onClientConnection);
        registration.registerEvent(MergeClientSoundEvent.class, this::onMergeClientSound);
    }

    private void onClientConnection(ClientVoicechatConnectionEvent event) {
        SvcSpeakerBridge.setSvcConnected(event.isConnected());
    }

    private void onMergeClientSound(MergeClientSoundEvent event) {
        if (!SvcSpeakerBridge.isSvcActive() && !event.getVoicechat().isDisconnected()) {
            SvcSpeakerBridge.setSvcConnected(true);
        }
        if (!SvcSpeakerBridge.isSpeakerEnabled()) {
            return;
        }
        short[] frame = SvcSpeakerBridge.pollFrame960();
        if (frame != null) {
            event.mergeAudio(frame);
        }
    }
}
