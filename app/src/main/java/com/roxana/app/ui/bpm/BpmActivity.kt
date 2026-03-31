package com.roxana.app.ui.bpm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.widget.TextView
import com.roxana.app.ui.BaseActivity
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.roxana.app.R
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_FATIGUE_LEVEL
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_HEART_RATE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_HR
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_HR_DATA
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_SENSOR_COMBINED

/**
 * BpmActivity - Pantalla mínima dedicada exclusivamente a mostrar el BPM recibido del reloj.
 * Puede recibir datos por dos vías:
 * 1) Broadcasts emitidos por PhoneDataListenerService
 * 2) Listener directo del MessageClient (Data Layer)
 */
class BpmActivity : BaseActivity() {

    private lateinit var tvTitle: TextView
    private lateinit var tvBpm: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvLastUpdate: TextView

    private var lastHr: Int = 0

    // Listener directo del MessageClient (recibe lo que envía WearDataSender desde el reloj)
    private val messageListener = MessageClient.OnMessageReceivedListener { event: MessageEvent ->
        when (event.path) {
            PATH_HR_DATA -> {
                val map = DataMap.fromByteArray(event.data)
                val hr = map.getInt(KEY_HEART_RATE, 0)
                val ts = map.getLong("timestamp", System.currentTimeMillis())
                updateHr(hr, ts, source = "DIRECT-HR")
            }
            PATH_SENSOR_COMBINED -> {
                val map = DataMap.fromByteArray(event.data)
                val hr = map.getInt(KEY_HR, 0)
                val ts = map.getLong("timestamp", System.currentTimeMillis())
                updateHr(hr, ts, source = "DIRECT-COMBINED")
            }
        }
    }

    // Receiver de respaldo: escucha los broadcasts del servicio
    private val dataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent ?: return
            when (intent.action) {
                "com.roxana.app.ACTION_HR_UPDATE" -> {
                    val hr = intent.getIntExtra("heart_rate", 0)
                    val ts = intent.getLongExtra("timestamp", System.currentTimeMillis())
                    updateHr(hr, ts, source = "HR")
                }
                "com.roxana.app.ACTION_SENSOR_UPDATE" -> {
                    val hr = intent.getIntExtra("hr", 0)
                    val ts = intent.getLongExtra("timestamp", System.currentTimeMillis())
                    updateHr(hr, ts, source = "COMBINED")
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bpm)

        tvTitle = findViewById(R.id.tvTitleBpm)
        tvBpm = findViewById(R.id.tvBpmValue)
        tvStatus = findViewById(R.id.tvConnStatus)
        tvLastUpdate = findViewById(R.id.tvLastUpdateBpm)

        tvBpm.text = getString(R.string.placeholder_dash)
        tvStatus.text = getString(R.string.bpm_waiting_watch_data)
        tvLastUpdate.text = getString(R.string.bpm_no_updates)

        // Cargar último HR de caché para mostrar algo de inmediato
        val prefs = getSharedPreferences("sensor_cache", MODE_PRIVATE)
        val cachedHr = prefs.getInt("last_hr", 0)
        val cachedTs = prefs.getLong("last_hr_ts", 0L)
        if (cachedHr > 0) {
            updateHr(cachedHr, cachedTs, source = "CACHE")
        }

    }

    override fun onResume() {
        super.onResume()
        // Registrar listener directo del MessageClient
        Wearable.getMessageClient(this).addListener(messageListener)

        // Registrar receiver de respaldo
        val filter = IntentFilter().apply {
            addAction("com.roxana.app.ACTION_HR_UPDATE")
            addAction("com.roxana.app.ACTION_SENSOR_UPDATE")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(dataReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(dataReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        // Quitar listener directo
        Wearable.getMessageClient(this).removeListener(messageListener)
        // Quitar receiver
        try { unregisterReceiver(dataReceiver) } catch (_: Exception) {}
    }

    private fun updateHr(hr: Int, timestamp: Long, source: String) {
        if (hr > 0) {
            lastHr = hr
            tvBpm.text = hr.toString()
            tvStatus.text = getString(R.string.bpm_connected_source, source)
            val diffSec = (System.currentTimeMillis() - timestamp) / 1000
            val freshness = when {
                diffSec < 5 -> getString(R.string.time_now)
                diffSec < 60 -> getString(R.string.time_seconds_ago, diffSec)
                else -> getString(R.string.time_minutes_ago, diffSec / 60)
            }
            tvLastUpdate.text = getString(R.string.bpm_last_update_format, freshness)
        }
    }

}
