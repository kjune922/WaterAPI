// 점검일지 상세 화면: 다른 사람이 이 점검일지의 분석을 확정하면 알림을 보여준다.
// 1. /ws 로 WebSocket 연결 (로그인 쿠키가 함께 가서 로그인한 사람만 연결된다)
// 2. /topic/inspections/{점검일지 id} 구독
// 3. 확정 알림이 오면 화면 위쪽에 안내를 띄우고, 아직 열려 있는 확정 폼의 버튼을 막는다 (이미 확정돼서 409가 나올 것이므로)
(function () {
    var script = document.currentScript;
    var inspectionId = script && script.dataset.inspectionId;
    if (!inspectionId || !window.StompJs) {
        return;
    }

    var protocol = location.protocol === "https:" ? "wss:" : "ws:";
    var client = new StompJs.Client({
        brokerURL: protocol + "//" + location.host + "/ws",
        reconnectDelay: 5000
    });

    client.onConnect = function () {
        client.subscribe("/topic/inspections/" + inspectionId, function (frame) {
            var notice = JSON.parse(frame.body);
            showNotice(notice.message);
        });
    };

    function showNotice(message) {
        var box = document.getElementById("confirm-notice");
        document.getElementById("confirm-notice-text").textContent = message;
        box.hidden = false;

        var form = document.getElementById("confirm-form");
        if (form) {
            var button = form.querySelector("button[type=submit]");
            if (button) {
                button.disabled = true;
                button.textContent = "이미 확정됨";
            }
        }
    }

    client.activate();
})();
