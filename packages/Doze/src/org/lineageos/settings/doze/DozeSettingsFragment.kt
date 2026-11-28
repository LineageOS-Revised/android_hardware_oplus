/*
 * SPDX-FileCopyrightText: 2021-2025 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.doze

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.SliderPreference

class DozeSettingsFragment :
    SettingsBasePreferenceFragment(), Preference.OnPreferenceChangeListener {
    private lateinit var alwaysOnDisplayPreference: SwitchPreferenceCompat
    private lateinit var edgeLightPreference: SwitchPreferenceCompat
    private lateinit var edgeLightColorPreference: ListPreference
    private lateinit var edgeLightCustomColorPreference: EditTextPreference

    private var pickUpPreference: ListPreference? = null
    private var pocketPreference: SwitchPreferenceCompat? = null

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.doze_settings, rootKey)

        val dozeEnabled = Utils.isDozeEnabled(requireContext())
        val switchBar = findPreference<MainSwitchPreference>(Utils.DOZE_ENABLE)!!
        switchBar.onPreferenceChangeListener = this
        switchBar.isChecked = dozeEnabled

        alwaysOnDisplayPreference = findPreference(Utils.ALWAYS_ON_DISPLAY)!!
        alwaysOnDisplayPreference.isEnabled = dozeEnabled
        alwaysOnDisplayPreference.isChecked = Utils.isAlwaysOnEnabled(requireContext())
        alwaysOnDisplayPreference.onPreferenceChangeListener = this

        edgeLightPreference = findPreference(Utils.EDGE_LIGHT)!!
        edgeLightPreference.isEnabled = dozeEnabled
        edgeLightPreference.isChecked = Utils.isEdgeLightEnabled(requireContext())
        edgeLightPreference.onPreferenceChangeListener = this

        val color = Utils.getEdgeLightColor(requireContext())
        edgeLightColorPreference = findPreference(Utils.EDGE_LIGHT_COLOR)!!
        edgeLightColorPreference.value =
            color.toString().takeIf { it in edgeLightColorPreference.entryValues }
                ?: Utils.EDGE_LIGHT_CUSTOM
        edgeLightColorPreference.onPreferenceChangeListener = this

        edgeLightCustomColorPreference = findPreference(Utils.EDGE_LIGHT_CUSTOM_COLOR)!!
        edgeLightCustomColorPreference.text =
            "#%06X".format(if (color == 0) 0xFFFFFF else color and 0xFFFFFF)
        edgeLightCustomColorPreference.isVisible =
            edgeLightColorPreference.value == Utils.EDGE_LIGHT_CUSTOM
        edgeLightCustomColorPreference.onPreferenceChangeListener = this

        findPreference<SliderPreference>(Utils.EDGE_LIGHT_THICKNESS)!!.apply {
            value = Utils.getEdgeLightThickness(requireContext())
            onPreferenceChangeListener = this@DozeSettingsFragment
        }

        findPreference<SliderPreference>(Utils.EDGE_LIGHT_SPEED)!!.apply {
            value = Utils.getEdgeLightSpeed(requireContext())
            onPreferenceChangeListener = this@DozeSettingsFragment
        }

        val pickupSensorCategory =
            preferenceScreen.findPreference<PreferenceCategory>(Utils.CATEGORY_PICKUP_SENSOR)!!
        if (getString(R.string.pickup_sensor_type).isEmpty()) {
            preferenceScreen.removePreference(pickupSensorCategory)
        }

        val proximitySensorCategory =
            preferenceScreen.findPreference<PreferenceCategory>(Utils.CATEGORY_PROXIMITY_SENSOR)!!
        if (getString(R.string.pocket_sensor_type).isEmpty()) {
            preferenceScreen.removePreference(proximitySensorCategory)
        }

        pickUpPreference = findPreference(Utils.GESTURE_PICK_UP_KEY)
        pickUpPreference?.isEnabled = dozeEnabled
        pickUpPreference?.onPreferenceChangeListener = this

        pocketPreference = findPreference(Utils.GESTURE_POCKET_KEY)
        pocketPreference?.isEnabled = dozeEnabled
        pocketPreference?.onPreferenceChangeListener = this

        // Hide AOD if not supported and set all its dependents otherwise
        if (!Utils.alwaysOnDisplayAvailable(requireContext())) {
            preferenceScreen.removePreference(alwaysOnDisplayPreference)
        } else {
            pickupSensorCategory.dependency = Utils.ALWAYS_ON_DISPLAY
            proximitySensorCategory.dependency = Utils.ALWAYS_ON_DISPLAY
        }
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        when (preference.key) {
            Utils.ALWAYS_ON_DISPLAY -> {
                val isChecked = newValue as Boolean
                Utils.enableAlwaysOn(requireContext(), isChecked)
            }
            Utils.EDGE_LIGHT -> Utils.enableEdgeLight(requireContext(), newValue as Boolean)
            Utils.EDGE_LIGHT_COLOR -> {
                val custom = newValue == Utils.EDGE_LIGHT_CUSTOM
                edgeLightCustomColorPreference.isVisible = custom
                Utils.setEdgeLightColor(
                    requireContext(),
                    if (custom) {
                        Color.parseColor(edgeLightCustomColorPreference.text)
                    } else {
                        (newValue as String).toInt()
                    },
                )
            }
            Utils.EDGE_LIGHT_CUSTOM_COLOR -> {
                val color =
                    runCatching { Color.parseColor(newValue as String) }.getOrNull() ?: return false
                Utils.setEdgeLightColor(requireContext(), color or Color.BLACK)
            }
            Utils.EDGE_LIGHT_THICKNESS ->
                Utils.setEdgeLightThickness(requireContext(), newValue as Int)
            Utils.EDGE_LIGHT_SPEED -> Utils.setEdgeLightSpeed(requireContext(), newValue as Int)
            Utils.DOZE_ENABLE -> {
                val isChecked = newValue as Boolean
                Utils.enableDoze(requireContext(), isChecked)
                Utils.checkDozeService(requireContext())

                if (!isChecked) {
                    Utils.enableAlwaysOn(requireContext(), false)
                    alwaysOnDisplayPreference.isChecked = false
                }

                alwaysOnDisplayPreference.isEnabled = isChecked
                edgeLightPreference.isEnabled = isChecked
                pickUpPreference?.isEnabled = isChecked
                pocketPreference?.isEnabled = isChecked
            }
        }

        handler.post { Utils.checkDozeService(requireContext()) }
        return true
    }
}
