"""Lazy model adapters, ported from FA-YOLOCR (fa_yolocr/models.py)."""
import os
import platform
import sys
os.environ.setdefault("FLAGS_use_mkldnn","0")
os.environ.setdefault("PADDLE_PDX_DISABLE_MODEL_SOURCE_CHECK","True")
import numpy as np
from PIL import Image
from .fusion import Candidate,clamp

def payload(r):
    # PaddleX results are dict-like; JSON property may wrap in "res".
    if isinstance(r,dict): return r.get("res",r)
    v=getattr(r,"json",None)
    if callable(v): v=v()
    if isinstance(v,dict): return v.get("res",v)
    return r

def torch_device(device):
    import torch
    if not torch.cuda.is_available() or device=="cpu":
        torch.set_num_threads(min(4,os.cpu_count() or 1))
    if device=="auto": return "cuda:0" if torch.cuda.is_available() else "cpu"
    if device=="gpu": return "cuda:0"
    return device

def paddle_backend():
    if sys.platform.startswith("linux") and platform.machine() in ("aarch64", "arm64"):
        return "static_executor"
    return "analysis_predictor"


class PaddleStaticExecutor:
    """Run PIR checkpoints on ARM64 without the native analysis predictor."""

    def __init__(self, model_path):
        import paddle

        self.paddle = paddle
        self.scope = paddle.static.Scope()
        self.executor = paddle.static.Executor(paddle.CPUPlace())
        with paddle.pir_utils.IrGuard(), paddle.static.scope_guard(self.scope):
            self.program, self.inputs, self.outputs = paddle.static.load_inference_model(
                str(model_path), self.executor
            )

    def __call__(self, x):
        with self.paddle.pir_utils.IrGuard(), self.paddle.static.scope_guard(self.scope):
            return self.executor.run(
                self.program, feed=dict(zip(self.inputs, x, strict=True)), fetch_list=self.outputs
            )


def paddle_predictor(api_class, model_name):
    if paddle_backend() == "analysis_predictor":
        return api_class(model_name=model_name, device="cpu", enable_mkldnn=False, cpu_threads=4)

    # Override only model execution, retaining PaddleX image and result processing.
    from paddlex.inference.models.base import BasePredictor
    from paddlex.inference.utils.official_models import official_models

    predictor_class = BasePredictor.get(model_name)

    class ExecutorPredictor(predictor_class):
        entities = ()

        def create_static_infer(self):
            return PaddleStaticExecutor(self.model_dir / self.MODEL_FILE_PREFIX)

    return ExecutorPredictor(model_dir=official_models[model_name], model_name=model_name, device="cpu")


class PaddleDetector:
    name="paddle"
    def __init__(self):
        from paddleocr import TextDetection
        self.model=paddle_predictor(TextDetection,"PP-OCRv5_mobile_det")
    def detect(self,image):
        import cv2
        arr=cv2.cvtColor(np.asarray(image),cv2.COLOR_RGB2BGR)
        r=payload(next(iter(self.model.predict(input=arr,batch_size=1))))
        out=[]
        for p in r["dt_polys"]:
            p=np.asarray(p,dtype=float).reshape(-1,2)
            out.append(p.tolist())
        return out

class YOLODetector:
    name="yolo"
    def __init__(self,weights,device="auto",imgsz=640,conf=.25):
        from ultralytics import YOLO
        self.model=YOLO(str(weights)); self.device=torch_device(device)
        self.imgsz=imgsz;self.conf=conf
    def detect(self,image):
        r=self.model.predict(source=image,device=self.device,imgsz=self.imgsz,conf=self.conf,verbose=False)[0]
        return [[[float(x1),float(y1)],[float(x2),float(y1)],[float(x2),float(y2)],[float(x1),float(y2)]] for x1,y1,x2,y2 in r.boxes.xyxy.cpu().numpy()]

class VietRecognizer:
    name="vietocr"
    def __init__(self,device,model_dir):
        from vietocr.tool.predictor import Predictor
        from vietocr.tool.config import Cfg
        from .weights import ensure_vietocr
        config_path,weights_path=ensure_vietocr(model_dir)
        cfg=Cfg.load_config_from_file(str(config_path))
        cfg["device"]=torch_device(device); cfg["cnn"]["pretrained"]=False
        cfg["predictor"]["beamsearch"]=False
        cfg["weights"]=str(weights_path)
        self.model=Predictor(cfg);self.model.model.eval()
    def recognize(self,image):
        import torch
        with torch.inference_mode():
            t,c=self.model.predict(image,return_prob=True)
        if c is None: raise RuntimeError("VietOCR did not return confidence; disable beam search.")
        return Candidate(self.name,str(t),clamp(float(c)))

class PaddleRecognizer:
    name="paddleocr"
    def __init__(self):
        from paddleocr import TextRecognition
        self.model=paddle_predictor(TextRecognition,"latin_PP-OCRv5_mobile_rec")
    def recognize(self,image):
        import cv2
        arr=cv2.cvtColor(np.asarray(image),cv2.COLOR_RGB2BGR)
        r=payload(next(iter(self.model.predict(input=arr,batch_size=1))))
        return Candidate(self.name,str(r["rec_text"]),clamp(r["rec_score"]))

class EasyRecognizer:
    name="easyocr"
    def __init__(self,device):
        import easyocr
        self.model=easyocr.Reader(["vi","en"],gpu=torch_device(device)!="cpu",detector=False,verbose=False)
    def recognize(self,image):
        arr=np.asarray(image.convert("L")); h,w=arr.shape
        results=self.model.recognize(arr,horizontal_list=[[0,w,0,h]],free_list=[],detail=1,paragraph=False)
        if not results: return Candidate(self.name,"",0.)
        return Candidate(self.name,str(results[0][1]),clamp(results[0][2]))

def get_detector(kind,weights,device):
    if kind=="paddle": return PaddleDetector()
    if kind!="yolo": raise ValueError("OCR_DETECTOR must be paddle or yolo.")
    if not weights or not os.path.isfile(weights): raise FileNotFoundError("OCR_YOLO_WEIGHTS does not point to a checkpoint.")
    return YOLODetector(weights,device)

def get_recognizers(device,model_dir):
    return [VietRecognizer(device,model_dir),PaddleRecognizer(),EasyRecognizer(device)]
