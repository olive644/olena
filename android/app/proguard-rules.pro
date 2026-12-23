# Regras de ofuscação do release. Vazio por enquanto: o app ainda só tem a tela inicial.

# sherpa-onnx: classes chamadas pelo JNI não podem ser renomeadas nem removidas.
-keep class com.k2fsa.sherpa.onnx.** { *; }

# Room cria o banco por reflexão (WorkDatabase_Impl, do WorkManager). Sem o construtor, o app cai ao abrir.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# Login com Google: o Credential Manager carrega o provedor do Play Services por reflexão.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }

# O otimizador do R8 quebrava o Perfil no app da loja: nome, seguidores e conquistas chegavam e sumiam antes da tela.
# Encolher e ofuscar continuam ligados; só a reescrita do código fica desligada.
-dontoptimize

# PdfBox cita um leitor JPEG 2000 opcional que o app não inclui.
-dontwarn com.gemalto.jp2.**
