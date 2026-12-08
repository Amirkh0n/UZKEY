package uz.ozkey.app

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.widget.EditText

/** Debug-only host with a plain EditText for the end-to-end typing test. */
class TypingTestActivity : Activity() {
    lateinit var field: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        field = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        setContentView(field)
        field.requestFocus()
    }
}
