package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.OntBackupProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "ont_flash_vault")

class VaultPreferencesRepository(private val context: Context) {

    private object Keys {
        val PON_SERIAL = stringPreferencesKey("pon_serial")
        val LOID = stringPreferencesKey("loid")
        val PLOAM_PASSWORD = stringPreferencesKey("ploam_password")
        val WAN_VLAN_ID = stringPreferencesKey("wan_vlan_id")
        val MAC_ADDRESS = stringPreferencesKey("mac_address")
        val SUPER_ADMIN_USER = stringPreferencesKey("super_admin_user")
        val NOTES = stringPreferencesKey("notes")
        val TARGET_ROUTER_IP = stringPreferencesKey("target_router_ip")
        val HTTP_PORT = intPreferencesKey("http_port")
        val TFTP_PORT = intPreferencesKey("tftp_port")
        val CHECKLIST_IDS = stringSetPreferencesKey("completed_checklist_ids")
    }

    val profileFlow: Flow<OntBackupProfile> = context.vaultDataStore.data.map { prefs ->
        OntBackupProfile(
            ponSerial = prefs[Keys.PON_SERIAL] ?: "",
            loid = prefs[Keys.LOID] ?: "",
            ploamPassword = prefs[Keys.PLOAM_PASSWORD] ?: "",
            wanVlanId = prefs[Keys.WAN_VLAN_ID] ?: "1030",
            macAddress = prefs[Keys.MAC_ADDRESS] ?: "",
            superAdminUser = prefs[Keys.SUPER_ADMIN_USER] ?: "adminpldt",
            notes = prefs[Keys.NOTES] ?: "",
            targetRouterIp = prefs[Keys.TARGET_ROUTER_IP] ?: "192.168.1.1",
            httpPort = prefs[Keys.HTTP_PORT] ?: 8080,
            tftpPort = prefs[Keys.TFTP_PORT] ?: 6969,
            completedChecklistIds = prefs[Keys.CHECKLIST_IDS] ?: emptySet()
        )
    }

    suspend fun saveProfile(profile: OntBackupProfile) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.PON_SERIAL] = profile.ponSerial
            prefs[Keys.LOID] = profile.loid
            prefs[Keys.PLOAM_PASSWORD] = profile.ploamPassword
            prefs[Keys.WAN_VLAN_ID] = profile.wanVlanId
            prefs[Keys.MAC_ADDRESS] = profile.macAddress
            prefs[Keys.SUPER_ADMIN_USER] = profile.superAdminUser
            prefs[Keys.NOTES] = profile.notes
            prefs[Keys.TARGET_ROUTER_IP] = profile.targetRouterIp
            prefs[Keys.HTTP_PORT] = profile.httpPort
            prefs[Keys.TFTP_PORT] = profile.tftpPort
            prefs[Keys.CHECKLIST_IDS] = profile.completedChecklistIds
        }
    }

    suspend fun updateChecklistItem(itemId: String, checked: Boolean) {
        context.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.CHECKLIST_IDS]?.toMutableSet() ?: mutableSetOf()
            if (checked) current.add(itemId) else current.remove(itemId)
            prefs[Keys.CHECKLIST_IDS] = current
        }
    }

    suspend fun updateNetworkPrefs(routerIp: String, httpPort: Int, tftpPort: Int) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.TARGET_ROUTER_IP] = routerIp
            prefs[Keys.HTTP_PORT] = httpPort
            prefs[Keys.TFTP_PORT] = tftpPort
        }
    }
}
