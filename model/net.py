"""The image network used on the phone: MobileNetV2 (ONNX) features plus our own small top layers."""
import numpy as np
import onnxruntime as ort
from PIL import Image

SIZE = 224
MEAN = np.array([0.485, 0.456, 0.406], np.float32)
STD = np.array([0.229, 0.224, 0.225], np.float32)


# ---- a few lines of protobuf, to ask the published model for its features as well ------------
def _varint(b, i):
    value = shift = 0
    while True:
        value |= (b[i] & 0x7F) << shift
        shift += 7
        i += 1
        if not b[i - 1] & 0x80:
            return value, i


def _fields(b):
    i = 0
    while i < len(b):
        key, i = _varint(b, i)
        number, wire = key >> 3, key & 7
        if wire == 2:
            size, i = _varint(b, i)
            yield number, b[i:i + size]
            i += size
        elif wire == 0:
            _, i = _varint(b, i)
        else:
            i += 8 if wire == 1 else 4


def _encode(v):
    out = bytearray()
    while True:
        out.append((v & 0x7F) | (0x80 if v > 0x7F else 0))
        v >>= 7
        if not v:
            return bytes(out)


def _nested(number, payload):
    return _encode(number << 3 | 2) + _encode(len(payload)) + payload


def add_feature_output(source, target):
    """Lists the pooled 1280-value layer as a second output. Returns its name."""
    model = open(source, "rb").read()
    name = None
    for number, graph in _fields(model):
        if number != 7:
            continue
        for n, node in _fields(graph):
            if n != 1:
                continue
            parts = list(_fields(node))
            op = next((v for k, v in parts if k == 4), b"")
            if op in (b"GlobalAveragePool", b"ReduceMean"):
                name = next(v for k, v in parts if k == 2)
    float_tensor = _nested(1, _encode(1 << 3) + _encode(1))
    info = _nested(1, name) + _nested(2, float_tensor)
    open(target, "wb").write(model + _nested(7, _nested(12, info)))
    return name.decode()


def to_array(im):
    a = np.asarray(im.convert("RGB").resize((SIZE, SIZE), Image.BILINEAR), np.float32) / 255.0
    return ((a - MEAN) / STD).transpose(2, 0, 1)


class Backbone:
    def __init__(self, path, feature_name, threads=0):
        options = ort.SessionOptions()
        options.intra_op_num_threads = threads
        self.session = ort.InferenceSession(path, options, providers=["CPUExecutionProvider"])
        self.input = self.session.get_inputs()[0].name
        self.feature = feature_name
        shape = self.session.get_inputs()[0].shape
        self.fixed_batch = shape[0] if isinstance(shape[0], int) else None

    def arrays(self, arrays):
        step = self.fixed_batch or 64
        out = []
        for i in range(0, len(arrays), step):
            batch = np.stack(arrays[i:i + step])
            f = self.session.run([self.feature], {self.input: batch})[0]
            out.append(f.reshape(len(batch), -1))
        return np.concatenate(out)


def head_forward(head, features):
    """Returns logits plus similarity to the closest class prototype, like Classifier.java."""
    z = (features - head["mean"]) / head["std"]
    hidden = np.maximum(0, z @ head["w1"] + head["b1"])
    logits = hidden @ head["w2"] + head["b2"]
    unit = features / (np.linalg.norm(features, axis=1, keepdims=True) + 1e-9)
    similarity = (unit @ head["prototypes"].T).max(1, keepdims=True)
    return np.concatenate([logits, similarity], 1)
