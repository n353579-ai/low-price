# 알림 음성 9개를 로컬 GPU 음성 서버(Qwen3-TTS, Apache 2.0)로 만든다. 서버: 사무실 PC tools/local-tts/server.py --engine qwen. 결과 wav 를 ffmpeg 로 mp3 로 바꿔 app/src/main/res/raw/voice_*.mp3 에 둔다.
import json, urllib.request, sys
PH = {
 "s2_a":"앞에 단속 카메라 있어요", "s2_b":"슬슬 속도 줄여볼까요", "s2_c":"단속 구간이에요, 조심해요",
 "s3_a":"딱지 뗄래?", "s3_b":"카메라 코앞이에요, 천천히", "s3_c":"지갑 지키자, 브레이크",
 "ov_a":"돈 내고 싶구나?", "ov_b":"속도 줄여요, 딱지 날아와요", "ov_c":"과속이에요! 브레이크!",
}
voice = sys.argv[1] if len(sys.argv)>1 else "sora"
for k,t in PH.items():
    req = urllib.request.Request("http://127.0.0.1:8765/tts", json.dumps({"text":t,"lang":"ko","voice":voice}).encode(), {"Content-Type":"application/json"})
    d = urllib.request.urlopen(req, timeout=120).read()
    open(f"./vo/{voice}_{k}.wav","wb").write(d); print(k, len(d), flush=True)
