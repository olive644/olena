# Regras de ofuscação do release. Vazio por enquanto: o app ainda só tem a tela inicial.

# sherpa-onnx: classes chamadas pelo JNI não podem ser renomeadas nem removidas.
-keep class com.k2fsa.sherpa.onnx.** { *; }
