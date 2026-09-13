package com.day.songcollection

import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.day.songcollection.ui.MainApp
import kotlinx.coroutines.flow.MutableSharedFlow
import java.nio.charset.Charset

class MainActivity : ComponentActivity() {
    val nfcPayloads = MutableSharedFlow<String>(extraBufferCapacity = 1)

    private var nfcWanted = false
    private val nfcAdapter by lazy { NfcAdapter.getDefaultAdapter(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MainApp()
        }
    }

    fun isNfcSupported(): Boolean = nfcAdapter != null
    fun isNfcEnabled(): Boolean = nfcAdapter?.isEnabled == true

    fun setNfcListening(enabled: Boolean) {
        nfcWanted = enabled
        if (enabled) enableNfc() else disableNfc()
    }

    override fun onResume() {
        super.onResume()
        if (nfcWanted) enableNfc()
    }

    override fun onPause() {
        disableNfc()
        super.onPause()
    }

    private fun enableNfc() {
        val adapter = nfcAdapter ?: return
        try {
            adapter.enableReaderMode(
                this,
                { tag -> readNdef(tag)?.let { nfcPayloads.tryEmit(it) } },
                NfcAdapter.FLAG_READER_NFC_A or
                    NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or
                    NfcAdapter.FLAG_READER_NFC_V,
                null
            )
        } catch (_: Exception) {
        }
    }

    private fun disableNfc() {
        try {
            nfcAdapter?.disableReaderMode(this)
        } catch (_: Exception) {
        }
    }

    private fun readNdef(tag: Tag): String? {
        val ndef = Ndef.get(tag) ?: return null
        return try {
            ndef.connect()
            val msg = ndef.ndefMessage ?: ndef.cachedNdefMessage ?: return null
            msg.records.joinToString("\n") { recordAsString(it) }.ifBlank { null }
        } catch (_: Exception) {
            null
        } finally {
            try {
                ndef.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun recordAsString(record: NdefRecord): String {
        record.toUri()?.toString()?.let { return it }
        val payload = record.payload
        if (record.tnf == NdefRecord.TNF_WELL_KNOWN &&
            record.type.contentEquals(NdefRecord.RTD_TEXT) &&
            payload.isNotEmpty()
        ) {
            val langLen = payload[0].toInt() and 0x3F
            if (1 + langLen < payload.size) {
                return String(payload, 1 + langLen, payload.size - 1 - langLen, Charset.forName("UTF-8"))
            }
        }
        return String(payload, Charset.forName("UTF-8"))
    }
}
