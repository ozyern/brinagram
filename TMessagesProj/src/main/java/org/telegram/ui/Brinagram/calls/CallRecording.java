package org.telegram.ui.Brinagram.calls;

import org.json.JSONException;
import org.json.JSONObject;

public final class CallRecording {

    public final long id;
    public final long account;
    public final long peerId;
    public final long callId;
    public final String peerName;
    public final boolean outgoing;
    public String title;
    public String transcript;
    public long durationMs;
    public long bytes;
    /** A path for private recordings, a content address for those kept in the device's folder. */
    public String location;
    boolean unfinished;

    CallRecording(long id, long account, long peerId, long callId, String peerName, boolean outgoing) {
        this.id = id;
        this.account = account;
        this.peerId = peerId;
        this.callId = callId;
        this.peerName = peerName;
        this.outgoing = outgoing;
        title = "";
        transcript = "";
        location = "";
    }

    public long startedAt() {
        return id;
    }

    public String name() {
        return title.isEmpty() ? peerName : title;
    }

    boolean isShared() {
        return location.startsWith("content:");
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("id", id).put("account", account).put("peer", peerId).put("call", callId).put("name", peerName)
            .put("out", outgoing).put("title", title).put("ms", durationMs).put("bytes", bytes).put("at", location).put("open", unfinished).put("text", transcript);
    }

    static CallRecording fromJson(JSONObject json) {
        final CallRecording recording = new CallRecording(json.optLong("id"), json.optLong("account"), json.optLong("peer"), json.optLong("call"), json.optString("name"), json.optBoolean("out"));
        recording.title = json.optString("title");
        recording.transcript = json.optString("text");
        recording.durationMs = json.optLong("ms");
        recording.bytes = json.optLong("bytes");
        recording.location = json.optString("at");
        recording.unfinished = json.optBoolean("open");
        return recording;
    }
}
