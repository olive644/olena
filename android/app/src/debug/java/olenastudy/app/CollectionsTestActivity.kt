package olenastudy.app

import androidx.activity.ComponentActivity
import android.os.Bundle
import android.view.WindowManager

/** Hospeda fixtures sem iniciar navegação, sessão ou preferências da pessoa. Somente no APK debug. */
class CollectionsTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
