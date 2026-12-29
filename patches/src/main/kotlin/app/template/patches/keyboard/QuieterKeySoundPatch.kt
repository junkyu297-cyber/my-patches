package app.template.patches.keyboard

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private object PlayKeySoundFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(string("Soundpool play()")),
)

@Suppress("unused")
val quieterKeySoundPatch = bytecodePatch(
    name = "Quieter key sound",
    description = "Lowers the key press volume. Written for Samsung Keyboard 5.9.40.75.",
    default = false,
) {
    val volumePercent = stringOption(
        key = "volumePercent",
        default = "10",
        values = mapOf(
            "5%" to "5",
            "10%" to "10",
            "20%" to "20",
            "30%" to "30",
        ),
        title = "Key sound volume (%)",
    )

    execute {
        val percent = volumePercent.value?.toIntOrNull()
        if (percent == null || percent !in 1..100) {
            throw PatchException("Volume must be a number from 1 to 100")
        }
        val scale = percent / 100f

        val method = PlayKeySoundFingerprint.method
        val list = method.instructions.toList()

        // Lệnh gọi đầu tiên trả về float là lệnh lấy âm lượng
        val call = list.indexOfFirst {
            val ref = (it as? ReferenceInstruction)?.reference as? MethodReference
            ref?.returnType == "F"
        }
        if (call < 0 || list[call + 1].opcode != Opcode.MOVE_RESULT) {
            throw PatchException("Key sound volume call not found")
        }

        val volume = (list[call + 1] as OneRegisterInstruction).registerA
        // Ở bản 5.9.40.75, v0 được ghi đè ngay sau đó nên dùng tạm được
        if (volume == 0 || volume > 15) {
            throw PatchException("Unexpected register v$volume")
        }

        method.addInstructions(
            call + 2,
            """
                const v0, ${scale.toRawBits()}
                mul-float/2addr v$volume, v0
            """,
        )
    }
}
