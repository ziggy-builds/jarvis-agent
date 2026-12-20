package com.jarvis.agent.tools

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.AlarmClock
import org.json.JSONObject

class SetAlarmTool(private val ctx: Context) : Tool {
    override val name = "set_alarm"
    override val spec = """set_alarm {"hour":0-23,"minute":0-59,"label":"text"}"""
    override fun run(args: JSONObject): String {
        val h = args.getInt("hour"); val m = args.optInt("minute", 0)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, h)
            putExtra(AlarmClock.EXTRA_MINUTES, m)
            putExtra(AlarmClock.EXTRA_MESSAGE, args.optString("label", "Jarvis"))
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
        return "Alarm set for %02d:%02d".format(h, m)
    }
}

class OpenAppTool(private val ctx: Context) : Tool {
    override val name = "open_app"
    override val spec = """open_app {"app":"app name"}"""
    override fun run(args: JSONObject): String {
        val wanted = args.getString("app").trim().lowercase()
        val pm = ctx.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val match = pm.queryIntentActivities(launcher, 0)
            .firstOrNull { it.loadLabel(pm).toString().lowercase().contains(wanted) }
            ?: return "No app found matching '$wanted'"
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return "Can't launch $wanted"
        ctx.startActivity(intent)
        return "Opened ${match.loadLabel(pm)}"
    }
}

class FlashlightTool(private val ctx: Context) : Tool {
    override val name = "flashlight"
    override val spec = """flashlight {"on":true|false}"""
    override fun run(args: JSONObject): String {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        // First camera in the list is not guaranteed to have a flash unit.
        val id = cm.cameraIdList.firstOrNull { camId ->
            cm.getCameraCharacteristics(camId)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "No flashlight"
        val on = args.optBoolean("on", true)
        cm.setTorchMode(id, on)
        return if (on) "Flashlight on" else "Flashlight off"
    }
}

class ToolRegistry(ctx: Context) {
    val tools: List<Tool> = listOf(SetAlarmTool(ctx), OpenAppTool(ctx), FlashlightTool(ctx))
    fun find(name: String) = tools.firstOrNull { it.name == name }
}
