package com.mahadigiweb.rakshak.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat

enum class WifiRiskLevel { SECURE, MODERATE, UNSAFE, UNAVAILABLE }

data class WifiSecurityStatus(
    val isWifiConnected: Boolean,
    val ssidDisplay: String,
    val securityStandard: String,
    val isOpenNetwork: Boolean,
    val privateDnsEnabled: Boolean,
    val linkSpeedMbps: Int?,
    val riskLevel: WifiRiskLevel,
    val explanation: String,
    val recommendations: List<String>
)

/**
 * Inspects current Wi-Fi link security using official ConnectivityManager & WifiManager APIs.
 * Honestly discloses scope and never claims to detect every passive network attack.
 */
class WifiSecurityAnalyzer(private val context: Context) {

    fun analyzeCurrentWifi(): WifiSecurityStatus {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps: LinkProperties? = activeNetwork?.let { cm.getLinkProperties(it) }

        if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return WifiSecurityStatus(
                isWifiConnected = false,
                ssidDisplay = "Not connected to Wi-Fi",
                securityStandard = "N/A",
                isOpenNetwork = false,
                privateDnsEnabled = linkProps?.isPrivateDnsActive == true,
                linkSpeedMbps = null,
                riskLevel = WifiRiskLevel.UNAVAILABLE,
                explanation = "Device is currently offline or using mobile cellular data.",
                recommendations = listOf("Connect to a trusted WPA2/WPA3 Wi-Fi network to analyze link security.")
            )
        }

        val hasLocationPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val wifiInfo: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (caps.transportInfo as? WifiInfo) ?: wifiManager.connectionInfo
        } else {
            wifiManager.connectionInfo
        }

        val rawSsid = wifiInfo?.ssid?.trim('"')
        val ssid = when {
            !hasLocationPermission -> "Hidden (Location permission not granted)"
            rawSsid.isNullOrBlank() || rawSsid == "<unknown ssid>" -> "Unavailable"
            else -> rawSsid
        }

        val securityType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wifiInfo != null) {
            when (wifiInfo.currentSecurityType) {
                WifiInfo.SECURITY_TYPE_OPEN -> "Open (Unencrypted)"
                WifiInfo.SECURITY_TYPE_WEP -> "WEP (Broken Legacy Encryption)"
                WifiInfo.SECURITY_TYPE_PSK -> "WPA2-PSK"
                WifiInfo.SECURITY_TYPE_SAE -> "WPA3-SAE"
                WifiInfo.SECURITY_TYPE_EAP, WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE -> "WPA2/WPA3-Enterprise"
                WifiInfo.SECURITY_TYPE_OWE -> "OWE (Enhanced Open)"
                else -> "Standard Encrypted / Unknown"
            }
        } else {
            "Encrypted Wi-Fi (API < 31 detailed cipher unavailable)"
        }

        val isOpen = securityType.startsWith("Open") || securityType.startsWith("WEP")
        val privateDns = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.isPrivateDnsActive == true
        } else {
            false
        }

        val riskLevel = when {
            securityType.startsWith("Open") || securityType.startsWith("WEP") -> WifiRiskLevel.UNSAFE
            !privateDns -> WifiRiskLevel.MODERATE
            else -> WifiRiskLevel.SECURE
        }

        val recommendations = mutableListOf<String>()
        if (isOpen) {
            recommendations.add("Avoid banking or sensitive logins on Open/WEP networks.")
        }
        if (!privateDns) {
            recommendations.add("Enable Private DNS (DNS-over-TLS) in Android Network Settings.")
        }
        recommendations.add("Note: Local Wi-Fi inspection checks encryption standards and cannot detect every rogue AP or upstream interception.")

        return WifiSecurityStatus(
            isWifiConnected = true,
            ssidDisplay = ssid,
            securityStandard = securityType,
            isOpenNetwork = isOpen,
            privateDnsEnabled = privateDns,
            linkSpeedMbps = wifiInfo?.linkSpeed,
            riskLevel = riskLevel,
            explanation = "Link encryption: $securityType. Private DNS active: ${if (privateDns) "Yes" else "No"}.",
            recommendations = recommendations
        )
    }
}
