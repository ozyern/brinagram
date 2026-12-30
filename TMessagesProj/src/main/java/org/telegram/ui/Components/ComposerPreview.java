package org.telegram.ui.Components;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;

/** The message field of a channel you own, shown for a channel that exists only in memory. It takes no touches, so it cannot send. */
public final class ComposerPreview {

    private static final long CHANNEL_ID = 1;

    private ComposerPreview() {
    }

    public static void show(Activity activity, int account, FrameLayout content) {
        final long self = UserConfig.getInstance(account).getClientUserId();
        final TLRPC.TL_channel channel = new TLRPC.TL_channel();
        channel.id = CHANNEL_ID;
        channel.title = "Preview";
        channel.creator = channel.broadcast = channel.signatures = true;
        channel.photo = new TLRPC.TL_chatPhotoEmpty();
        MessagesController.getInstance(account).putChat(channel, true);

        final TLRPC.TL_channels_sendAsPeers peers = new TLRPC.TL_channels_sendAsPeers();
        peers.peers.add(peer(new TLRPC.TL_peerChannel(), CHANNEL_ID, 0));
        peers.peers.add(peer(new TLRPC.TL_peerUser(), 0, self));

        final Bundle args = new Bundle();
        args.putLong("chat_id", CHANNEL_ID);
        final ChatActivity chat = new ChatActivity(args);
        chat.setCurrentAccount(account);
        final SizeNotifierFrameLayout holder = new SizeNotifierFrameLayout(activity);
        holder.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        final ChatActivityEnterView composer = new ChatActivityEnterView(activity, holder, chat, true);
        composer.setDelegate(new Silent(peers));
        composer.setDialogId(-CHANNEL_ID, account);
        composer.setAllowStickersAndGifs(true, true, true);
        composer.updateSendAsButton(false);
        holder.addView(composer, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM, 0, 0, 0, 40));
        final View shield = new View(activity);
        shield.setOnClickListener(v -> {
            composer.onDestroy();
            ((ViewGroup) holder.getParent()).removeView(holder);
        });
        holder.addView(shield, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        content.addView(holder, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 160, Gravity.BOTTOM));
        AndroidUtilities.runOnUIThread(composer::requestLayout);
    }

    private static TLRPC.TL_sendAsPeer peer(TLRPC.Peer peer, long channel, long user) {
        peer.channel_id = channel;
        peer.user_id = user;
        final TLRPC.TL_sendAsPeer sendAs = new TLRPC.TL_sendAsPeer();
        sendAs.peer = peer;
        return sendAs;
    }

    private static final class Silent implements ChatActivityEnterView.ChatActivityEnterViewDelegate {
        private final TLRPC.TL_channels_sendAsPeers peers;

        Silent(TLRPC.TL_channels_sendAsPeers peers) {
            this.peers = peers;
        }

        @Override
        public TLRPC.TL_channels_sendAsPeers getSendAsPeers() {
            return peers;
        }

        @Override
        public void onMessageSend(CharSequence message, boolean notify, int scheduleDate, int scheduleRepeatPeriod, long payStars) {}
        @Override
        public void needSendTyping() {}
        @Override
        public void onTextChanged(CharSequence text, boolean bigChange, boolean fromDraft) {}
        @Override
        public void onTextSelectionChanged(int start, int end) {}
        @Override
        public void onTextSpansChanged(CharSequence text) {}
        @Override
        public void onAttachButtonHidden() {}
        @Override
        public void onAttachButtonShow() {}
        @Override
        public void onWindowSizeChanged(int size) {}
        @Override
        public void onStickersTab(boolean opened) {}
        @Override
        public void onMessageEditEnd(boolean loading) {}
        @Override
        public void didPressAttachButton() {}
        @Override
        public void needStartRecordVideo(int state, boolean notify, int scheduleDate, int scheduleRepeatPeriod, int ttl, long effectId, long stars) {}
        @Override
        public void toggleVideoRecordingPause() {}
        @Override
        public boolean isVideoRecordingPaused() {
            return false;
        }
        @Override
        public void needChangeVideoPreviewState(int state, float seekProgress) {}
        @Override
        public void onSwitchRecordMode(boolean video) {}
        @Override
        public void onPreAudioVideoRecord() {}
        @Override
        public void needStartRecordAudio(int state) {}
        @Override
        public void needShowMediaBanHint() {}
        @Override
        public void onStickersExpandedChange() {}
        @Override
        public void onUpdateSlowModeButton(View button, boolean show, CharSequence time) {}
        @Override
        public void onSendLongClick() {}
        @Override
        public void onAudioVideoInterfaceUpdated() {}
    }
}
