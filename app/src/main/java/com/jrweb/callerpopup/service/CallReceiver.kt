package com.jrweb.callerpopup.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.TelephonyManager
import com.jrweb.callerpopup.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        if (state == TelephonyManager.EXTRA_STATE_RINGING) {
            @Suppress("DEPRECATION")
            val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            if (!incomingNumber.isNullOrBlank()) {
                val normalized = AppDatabase.normalizePhone(incomingNumber)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = AppDatabase.getDatabase(context)
                        val customerDetails = db.dao().getCustomerByPhone(normalized)
                        if (customerDetails != null) {
                            val serviceIntent = Intent(context, FloatingPopupService::class.java).apply {
                                putExtra("CUSTOMER_NAME", customerDetails.customer.name)
                                putExtra("CUSTOMER_PHONE", customerDetails.customer.rawPhone)
                                putExtra("TAG_NAME", customerDetails.tag?.name ?: "بدون برچسب")
                                putExtra("TAG_COLOR", customerDetails.tag?.colorHex ?: "#4A148C")
                                val fieldsText = customerDetails.fields.joinToString("\n") {
                                    "• ${it.fieldKey}: ${it.fieldValue}"
                                }
                                putExtra("FIELDS_TEXT", fieldsText)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                context.startForegroundService(serviceIntent)
                            } else {
                                context.startService(serviceIntent)
                            }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        } else if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            context.stopService(Intent(context, FloatingPopupService::class.java))
        }
    }
}
