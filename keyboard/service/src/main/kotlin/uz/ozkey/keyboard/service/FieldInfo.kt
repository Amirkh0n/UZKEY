package uz.ozkey.keyboard.service

import android.text.InputType
import android.view.inputmethod.EditorInfo
import uz.ozkey.core.model.LayerId
import uz.ozkey.keyboard.engine.InputPolicy

/** TYPE_NULL fields (terminals such as Termux) only understand key events. */
fun isRawField(inputType: Int) = inputType == InputType.TYPE_NULL

fun policyFor(inputType: Int, imeOptions: Int): InputPolicy {
    if (isRawField(inputType)) return InputPolicy.RESTRICTED.copy(developerModeAllowed = true, rawTerminal = true)
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    val password = when (inputType and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else -> false
    }
    if (password) return InputPolicy.RESTRICTED
    return InputPolicy(
        // Only ordinary text: no corrections in addresses, numbers or phone fields.
        suggestionsAllowed = inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT &&
            inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS == 0 &&
            variation != InputType.TYPE_TEXT_VARIATION_URI &&
            variation != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS &&
            variation != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        learningAllowed = imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0,
        clipboardHistoryAllowed = true,
        developerModeAllowed = true,
        capSentences = inputType and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES != 0,
    )
}

fun initialLayer(inputType: Int): LayerId = when (inputType and InputType.TYPE_MASK_CLASS) {
    InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME -> LayerId.NUMBERS
    else -> LayerId.LETTERS
}
