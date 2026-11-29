export class WebRtcCallController {
  constructor(socketClient, apiBaseUrl, getToken) {
    this.socket = socketClient;
    this.apiBaseUrl = apiBaseUrl;
    this.getToken = getToken;
    this.pc = null;
    this.localStream = null;
    this.activeCallId = null;
    this.peerUserId = null;
  }

  async startCall(calleeUserId, callType = "voice") {
    const res = await fetch(`${this.apiBaseUrl}/api/calls`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${this.getToken()}`
      },
      body: JSON.stringify({ calleeId: calleeUserId, callType })
    });
    const data = await res.json();
    if (!data.success) throw new Error(data.message || "Gagal memulai panggilan");

    this.activeCallId = data.data.call.id;
    this.peerUserId = calleeUserId;

    this.localStream = await navigator.mediaDevices.getUserMedia({
      audio: true,
      video: callType === "video" ? { width: { ideal: 640 }, height: { ideal: 480 }, frameRate: { ideal: 24 } } : false
    });

    const localEl = document.getElementById("localVideoEl");
    if (localEl) localEl.srcObject = this.localStream;

    this.pc = new RTCPeerConnection({ iceServers: data.data.iceServers });
    this.localStream.getTracks().forEach((track) => this.pc.addTrack(track, this.localStream));

    this.pc.ontrack = (event) => {
      const remoteEl = document.getElementById("remoteVideoEl");
      if (remoteEl && event.streams[0]) {
        remoteEl.srcObject = event.streams[0];
      }
    };

    this.pc.onicecandidate = (event) => {
      if (event.candidate) {
        this.socket.sendEvent("webrtc:ice-candidate", {
          callId: this.activeCallId,
          targetUserId: this.peerUserId,
          candidate: event.candidate
        });
      }
    };

    const offer = await this.pc.createOffer();
    await this.pc.setLocalDescription(offer);
    this.socket.sendEvent("webrtc:offer", {
      callId: this.activeCallId,
      targetUserId: this.peerUserId,
      sdp: offer
    });
  }

  endCall() {
    if (this.localStream) {
      this.localStream.getTracks().forEach((t) => t.stop());
      this.localStream = null;
    }
    if (this.pc) {
      this.pc.close();
      this.pc = null;
    }
    if (this.activeCallId) {
      fetch(`${this.apiBaseUrl}/api/calls/${this.activeCallId}/end`, {
        method: "POST",
        headers: { Authorization: `Bearer ${this.getToken()}` }
      }).catch(() => {});
      this.activeCallId = null;
    }
  }
}
