package com.smartcontrol.next.data.protocol

import org.json.JSONObject

/**
 * Encodes/decodes JSON payloads compatible with the original SmartControl_Android_MQTT firmware.
 */
object ProtocolCodec {

    const val UDP_REPORT_CMD = "{\"cmd\":\"device report\"}"

    fun normalizeMac(raw: String): String =
        raw.lowercase().replace(":", "").replace("-", "").trim()

    fun isValidMac(raw: String): Boolean =
        Regex("^[0-9a-f]{12}$").matches(normalizeMac(raw))

    fun defaultPlugName(type: DeviceType, index: Int): String = when (type) {
        DeviceType.DC1 -> if (index == 0) "总开关" else "插口 $index"
        DeviceType.TC1 -> "插口 ${index + 1}"
        DeviceType.MOPS -> "主开关"
        else -> "通道 ${index + 1}"
    }

    fun buildQueryState(type: DeviceType, mac: String): String {
        val m = normalizeMac(mac)
        val root = JSONObject().put("mac", m)
        when (type) {
            DeviceType.TC1, DeviceType.DC1 -> {
                root.put("version", JSONObject.NULL)
                for (i in 0 until type.plugCount) {
                    val setting = JSONObject().put("name", JSONObject.NULL)
                    val plug = JSONObject()
                        .put("on", JSONObject.NULL)
                        .put("setting", setting)
                    root.put("plug_$i", plug)
                }
            }
            DeviceType.MOPS -> {
                root.put("on", JSONObject.NULL)
                for (i in 0..4) {
                    root.put("task_$i", JSONObject.NULL)
                }
            }
            else -> {
                root.put("version", JSONObject.NULL)
            }
        }
        return root.toString()
    }

    fun buildQueryPlugTasks(mac: String, plugIndex: Int): String {
        val setting = JSONObject().put("name", JSONObject.NULL)
        for (i in 0..4) {
            setting.put("task_$i", JSONObject())
        }
        return JSONObject()
            .put("mac", normalizeMac(mac))
            .put("plug_$plugIndex", JSONObject().put("on", JSONObject.NULL).put("setting", setting))
            .toString()
    }

    fun buildSetPlugOn(type: DeviceType, mac: String, plugIndex: Int, on: Boolean): String {
        val m = normalizeMac(mac)
        val value = if (on) 1 else 0
        return if (type == DeviceType.MOPS) {
            JSONObject().put("mac", m).put("on", value).toString()
        } else {
            JSONObject()
                .put("mac", m)
                .put("plug_$plugIndex", JSONObject().put("on", value))
                .toString()
        }
    }

    fun buildSetAllPlugsOn(type: DeviceType, mac: String, on: Boolean): String {
        val m = normalizeMac(mac)
        val value = if (on) 1 else 0
        if (type == DeviceType.MOPS) {
            return JSONObject().put("mac", m).put("on", value).toString()
        }
        val root = JSONObject().put("mac", m)
        for (i in 0 until type.plugCount) {
            root.put("plug_$i", JSONObject().put("on", value))
        }
        return root.toString()
    }

    fun buildRenamePlug(deviceName: String, mac: String, plugIndex: Int, newName: String): String =
        JSONObject()
            .put("name", deviceName)
            .put("mac", normalizeMac(mac))
            .put(
                "plug_$plugIndex",
                JSONObject().put("setting", JSONObject().put("name", newName))
            )
            .toString()

    fun buildSetPlugTask(
        type: DeviceType,
        mac: String,
        plugIndex: Int,
        task: PlugTask
    ): String {
        val m = normalizeMac(mac)
        val taskJson = JSONObject()
            .put("hour", task.hour.coerceIn(0, 23))
            .put("minute", task.minute.coerceIn(0, 59))
            .put("repeat", task.repeatMask and 0x7F)
            .put("action", if (task.action != 0) 1 else 0)
            .put("on", if (task.enabled) 1 else 0)

        return if (type == DeviceType.MOPS) {
            JSONObject()
                .put("mac", m)
                .put("task_${task.index}", taskJson)
                .toString()
        } else {
            JSONObject()
                .put("mac", m)
                .put(
                    "plug_$plugIndex",
                    JSONObject().put("setting", JSONObject().put("task_${task.index}", taskJson))
                )
                .toString()
        }
    }

    fun buildSyncMqttConfig(
        deviceName: String,
        mac: String,
        mqttHost: String,
        mqttPort: Int,
        mqttUser: String,
        mqttPassword: String
    ): String {
        val cleanedHost = mqttHost.trim()
            .removePrefix("tcp://")
            .removePrefix("ssl://")
            .substringBefore(":")
            .trimEnd('/')
        val setting = JSONObject()
            .put("mqtt_uri", cleanedHost)
            .put("mqtt_port", mqttPort)
            .put("mqtt_user", mqttUser)
            .put("mqtt_password", mqttPassword)
        return JSONObject()
            .put("name", deviceName)
            .put("mac", normalizeMac(mac))
            .put("setting", setting)
            .toString()
    }

    fun parseDiscoveredDevice(ip: String, payload: String): DiscoveredDevice? {
        return runCatching {
            val obj = JSONObject(payload)
            if (!obj.has("mac") || !obj.has("type") || !obj.has("name")) return null
            val mac = normalizeMac(obj.getString("mac"))
            if (!isValidMac(mac)) return null
            val type = DeviceType.fromCode(obj.getInt("type"))
            val name = obj.getString("name").ifBlank { type.displayName }
            DiscoveredDevice(mac = mac, name = name, type = type, ip = ip)
        }.getOrNull()
    }

    fun parseTask(index: Int, json: JSONObject): PlugTask? {
        if (!json.has("hour") || !json.has("minute") || !json.has("repeat") || !json.has("action") || !json.has("on")) {
            return null
        }
        return PlugTask(
            index = index,
            hour = json.optInt("hour", 0),
            minute = json.optInt("minute", 0),
            repeatMask = json.optInt("repeat", 0),
            action = json.optInt("action", 1),
            enabled = json.optInt("on", 0) != 0
        )
    }

    fun parseIncomingState(
        previous: DeviceRuntimeState,
        type: DeviceType,
        transport: TransportKind,
        topic: String?,
        payload: String,
        nowMs: Long
    ): DeviceRuntimeState? {
        // availability topic is plain text: "1" online, "0" offline
        if (topic != null && topic.endsWith("/availability")) {
            return previous.copy(
                online = payload.trim() == "1",
                lastSeenMs = nowMs,
                lastTransport = transport
            )
        }

        val obj = runCatching { JSONObject(payload) }.getOrNull() ?: return null
        val mac = obj.optString("mac", "").let(::normalizeMac)
        if (mac != normalizeMac(previous.mac)) return null

        var next = previous.copy(
            online = true,
            lastSeenMs = nowMs,
            lastTransport = transport
        )

        if (obj.has("version") && !obj.isNull("version")) {
            next = next.copy(firmwareVersion = obj.optString("version"))
        }

        if (obj.has("power") && !obj.isNull("power")) {
            val raw = obj.optString("power").trim()
            if (raw == "-1") {
                next = next.copy(powerError = true, powerWatts = null)
            } else {
                val watts = raw.toDoubleOrNull()
                if (watts != null && !watts.isNaN() && watts.isFinite()) {
                    next = next.copy(powerWatts = watts, powerError = false)
                }
            }
        }

        if (obj.has("voltage") && !obj.isNull("voltage")) {
            obj.optString("voltage").trim().toDoubleOrNull()?.takeIf { it.isFinite() }?.let {
                next = next.copy(voltageVolts = it)
            }
        }

        if (obj.has("current") && !obj.isNull("current")) {
            obj.optString("current").trim().toDoubleOrNull()?.takeIf { it.isFinite() }?.let {
                next = next.copy(currentAmps = it)
            }
        }

        if (obj.has("total_time") && !obj.isNull("total_time")) {
            next = next.copy(totalTimeSeconds = obj.optLong("total_time", 0L).coerceAtLeast(0L))
        }

        if (obj.has("setting") && obj.optJSONObject("setting")?.has("mqtt_uri") == true) {
            val s = obj.getJSONObject("setting")
            next = next.copy(
                statusNote = "MQTT 已同步: ${s.optString("mqtt_uri")}:${s.optInt("mqtt_port")}"
            )
        }

        if (type == DeviceType.MOPS) {
            if (obj.has("on") && !obj.isNull("on")) {
                next = next.copy(singleSwitchOn = obj.optInt("on", 0) != 0)
            }
            val updatedTasks = next.singleTasks.associateBy { it.index }.toMutableMap()
            var taskChanged = false
            for (i in 0..4) {
                val tObj = obj.optJSONObject("task_$i") ?: continue
                val parsed = parseTask(i, tObj) ?: continue
                updatedTasks[i] = parsed
                taskChanged = true
            }
            if (taskChanged) {
                next = next.copy(singleTasks = updatedTasks.values.sortedBy { it.index })
            }
        } else {
            val plugMap = next.plugs.toMutableMap()
            for (i in 0 until type.plugCount) {
                val plugObj = obj.optJSONObject("plug_$i") ?: continue
                val current = plugMap[i] ?: PlugChannel(i, defaultPlugName(type, i))
                var updated = current
                if (plugObj.has("on") && !plugObj.isNull("on")) {
                    updated = updated.copy(isOn = plugObj.optInt("on", 0) != 0)
                }
                val settingObj = plugObj.optJSONObject("setting")
                if (settingObj != null) {
                    if (settingObj.has("name") && !settingObj.isNull("name")) {
                        val name = settingObj.optString("name")
                        if (name.isNotBlank()) updated = updated.copy(name = name)
                    }
                    val taskMap = updated.tasks.associateBy { it.index }.toMutableMap()
                    var changed = false
                    for (t in 0..4) {
                        val tObj = settingObj.optJSONObject("task_$t") ?: continue
                        val parsed = parseTask(t, tObj) ?: continue
                        taskMap[t] = parsed
                        changed = true
                    }
                    if (changed) {
                        updated = updated.copy(tasks = taskMap.values.sortedBy { it.index })
                    }
                }
                plugMap[i] = updated
            }
            next = next.copy(plugs = plugMap)
        }

        return next
    }
}
