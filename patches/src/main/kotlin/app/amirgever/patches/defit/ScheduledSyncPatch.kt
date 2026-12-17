package app.amirgever.patches.defit

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val RECEIVER = "app.amirgever.patches.defit.extension.SyncSchedule"

private val scheduleManifest = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { doc ->
            val application = doc.getElementsByTagName("application").item(0)
            for (permission in listOf("SCHEDULE_EXACT_ALARM", "RECEIVE_BOOT_COMPLETED")) {
                doc.documentElement.insertBefore(doc.createElement("uses-permission").apply {
                    setAttribute("android:name", "android.permission.$permission")
                }, application)
            }
            application.appendChild(doc.createElement("receiver").apply {
                setAttribute("android:name", RECEIVER)
                setAttribute("android:exported", "false")
                appendChild(doc.createElement("intent-filter").apply {
                    for (action in listOf("BOOT_COMPLETED", "TIMEZONE_CHANGED", "TIME_SET", "MY_PACKAGE_REPLACED")) {
                        appendChild(doc.createElement("action").apply {
                            setAttribute("android:name", "android.intent.action.$action")
                        })
                    }
                })
            })
        }
    }
}

@Suppress("unused")
val scheduledSyncPatch = bytecodePatch(
    name = "Scheduled Sync",
    description = "Schedule daily, weekly or custom syncs with a time or distance limit.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_DEFIT)
    dependsOn(scheduleManifest, autoStopDistancePatch, unlimitedTimeBypassPatch)
    execute {
        val type = "L${RECEIVER.replace('.', '/')};"
        val main = mutableClassDefBy("Lcom/googlefit/tester/MainActivity;")
        val suffix = if (main.methods.any { it.name == "updateUIAdTime" }) "12" else "l"
        val listener = mutableClassDefBy("Lcom/googlefit/tester/MainActivity\$$suffix;")
            .methods.first { it.name == "onCheckedChanged" }

        // Resolve the timestamp setter and sync dispatchers from the switch,
        // including on builds where DeFit's utility classes are obfuscated.
        val calls = listener.implementation!!.instructions.filter { it.opcode == Opcode.INVOKE_STATIC }
            .mapNotNull { (it as ReferenceInstruction).reference as? MethodReference }
        val reset = calls.single { it.toString().endsWith("(Landroid/content/Context;J)V") }
        val dispatch = calls.dropWhile { it != reset }.filter {
            it.toString().endsWith("(Landroid/content/Context;)V")
        }
        require(dispatch.isNotEmpty()) { "Missing DeFit sync dispatcher" }
        val receiver = mutableClassDefBy(type)
        receiver.methods.first { it.name == "resetTimestamp" }.addInstructions(
            0, "invoke-static {p0, p1, p2}, $reset"
        )
        receiver.methods.first { it.name == "dispatchSync" }.addInstructions(
            0, dispatch.joinToString("\n") { "invoke-static {p0}, $it" }
        )
        main.methods.first { it.name == "onResume" }.addInstructions(
            0, "invoke-static {p0}, $type->setup(Landroid/app/Activity;)V"
        )
        listener.addInstructions(
            0, "invoke-static {p1, p2}, $type->manual(Landroid/widget/CompoundButton;Z)V"
        )
    }
}
