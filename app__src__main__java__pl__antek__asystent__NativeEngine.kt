package pl.antek.asystent

object NativeEngine {
    init { System.loadLibrary("asystent_jni") }
    external fun loadModel(path: String): Boolean
    external fun generate(prompt: String, maxTokens: Int): String
    external fun cancel()
}
