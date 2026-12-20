# (v2120) تحويل موديل GantMan nsfw_model (MobileNetV2 140، MIT) من TFLite لصيغة JNSF اللي بيقراها NsfwNet.kt (أوزان int8 لكل قناة، حوالي 6 ميجا).
# المصدر: https://github.com/GantMan/nsfw_model/releases/tag/1.1.0 (nsfw_mobilenet_v2_140_224.zip ← saved_model.tflite). الترخيص MIT مع تنبيه الريبو إن فيه مواد طرف تالت بتراخيص مختلفة.
# التشغيل: pip install tflite numpy ثم عدّل src تحت وشغّل. النتيجة اتقارنت بـLiteRT الأصلي: نفس الفئة في كل العيّنات وأقصى فرق في الاحتمالات 0.07.
import tflite, numpy as np, struct, sys
src='/tmp/mobilenet_v2_140_224/saved_model.tflite'
b=open(src,'rb').read()
m=tflite.Model.GetRootAsModel(b,0); g=m.Subgraphs(0)
names={v:k for k,v in tflite.BuiltinOperator.__dict__.items() if not k.startswith('_')}
def const(k):
    t=g.Tensors(k); bb=m.Buffers(t.Buffer())
    if bb.DataLength()==0: return None
    return np.frombuffer(bb.DataAsNumpy().tobytes(),dtype=np.float32).reshape(tuple(t.ShapeAsNumpy()))
T={'CONV_2D':1,'DEPTHWISE_CONV_2D':2,'ADD':3,'MUL':4,'SUB':5,'AVERAGE_POOL_2D':6,'FULLY_CONNECTED':7,'SOFTMAX':8}
# tensor id remap: only activations
remap={}
def rid(k):
    if k not in remap: remap[k]=len(remap)
    return remap[k]
ops=[]
inp=int(g.Inputs(0)); outp=int(g.Outputs(0))
rid(inp)
for i in range(g.OperatorsLength()):
    op=g.Operators(i); code=m.OperatorCodes(op.OpcodeIndex()); n=names[max(code.BuiltinCode(),code.DeprecatedBuiltinCode())]
    ins=list(op.InputsAsNumpy()); o=op.BuiltinOptions()
    rec=dict(t=T[n],act=0,stride=1,a=0xFFFF,b=0xFFFF,out=0,w=None,bias=None,c=0.0,k=0)
    if n in('CONV_2D','DEPTHWISE_CONV_2D'):
        x=(tflite.Conv2DOptions if n=='CONV_2D' else tflite.DepthwiseConv2DOptions)(); x.Init(o.Bytes,o.Pos)
        assert x.Padding()==0 and x.StrideW()==x.StrideH() and x.FusedActivationFunction() in(0,3)
        if n!='CONV_2D': assert x.DepthMultiplier()==1
        rec['act']=x.FusedActivationFunction(); rec['stride']=x.StrideW()
        rec['a']=rid(ins[0]); rec['w']=const(ins[1]); rec['bias']=const(ins[2])
    elif n in('ADD','MUL','SUB'):
        c0=const(ins[0]); c1=const(ins[1])
        if c1 is not None: assert c1.size==1; rec['a']=rid(ins[0]); rec['c']=float(c1.ravel()[0]); rec['k']=1
        else: rec['a']=rid(ins[0]); rec['b']=rid(ins[1])
        assert c0 is None
    elif n=='AVERAGE_POOL_2D':
        x=tflite.Pool2DOptions(); x.Init(o.Bytes,o.Pos); rec['a']=rid(ins[0]); rec['k']=x.FilterWidth(); assert x.FilterWidth()==x.FilterHeight()
    elif n=='FULLY_CONNECTED':
        rec['a']=rid(ins[0]); rec['w']=const(ins[1]); rec['bias']=const(ins[2])
    elif n=='SOFTMAX': rec['a']=rid(ins[0])
    rec['out']=rid(int(op.Outputs(0)))
    ops.append(rec)
assert remap[outp]==ops[-1]['out']
# last use for freeing
last={}
for i,r in enumerate(ops):
    for k in('a','b'):
        if r[k]!=0xFFFF: last[r[k]]=i
out=bytearray(b'JNSF'+bytes([1]))
out+=struct.pack('<HHHH',len(remap),remap[inp],ops[-1]['out'],len(ops))
for i,r in enumerate(ops):
    free=[t for t in(r['a'],r['b']) if t!=0xFFFF and last[t]==i and t!=ops[-1]['out']]
    out+=struct.pack('<BBBHHH',r['t'],r['act'],r['stride'],r['a'],r['b'],r['out'])
    out+=struct.pack('<fH',r['c'],r['k'])
    out+=struct.pack('<B',len(free))+b''.join(struct.pack('<H',f) for f in free)
    if r['w'] is not None:
        w=r['w']
        if r['t']==7: cout,cin=w.shape; kh=kw=1
        elif r['t']==1: cout,kh,kw,cin=w.shape
        else: _,kh,kw,cout=w.shape; cin=cout; w=w.reshape(kh,kw,cout)
        # per-output-channel symmetric int8
        wf=w.reshape(cout,-1) if r['t']!=2 else w.reshape(kh*kw,cout).T
        sc=np.maximum(np.abs(wf).max(axis=1),1e-8)/127.0
        q=np.clip(np.round(wf/sc[:,None]),-127,127).astype(np.int8)
        out+=struct.pack('<HHHH',kh,kw,cin,cout)
        out+=sc.astype('<f4').tobytes()+r['bias'].astype('<f4').tobytes()
        # layout: conv OHWI -> [cout][kh*kw*cin]; dw -> [cout][kh*kw]; fc [cout][cin]
        out+=q.tobytes()
open('nsfw_gantman.jnsf','wb').write(out)
print(len(out),'bytes ops',len(ops),'tensors',len(remap))
