package com.epsystem.app.ui.settings

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.epsystem.app.R
import com.epsystem.app.data.local.SettingsPreferences
import com.epsystem.app.data.model.AppSettings
import com.epsystem.app.data.repository.AuthRepository
import com.epsystem.app.data.repository.DoorRepository
import com.epsystem.app.databinding.FragmentSettingsBinding
import com.epsystem.app.ui.main.MainActivity
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Settings fragment for app configuration
 */
class SettingsFragment : Fragment() {
    
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    
    private val doorRepository = DoorRepository()
    private val authRepository = AuthRepository()
    private var currentSettings: AppSettings? = null
    private lateinit var settingsPrefs: SettingsPreferences
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        settingsPrefs = SettingsPreferences(requireContext())
        setupViews()
        loadSettings()
    }
    
    private fun setupViews() {
        binding.apply {
            // Jenis Notifikasi
            rowJenisNotifikasi.setOnClickListener {
                showNotificationTypeDialog()
            }
            
            // Suara Peringatan
            rowSuaraPeringatan.setOnClickListener {
                showSoundSettingsDialog()
            }
            
            // Manajemen ESP32
            rowManajemenEsp32.setOnClickListener {
                showEsp32ManagementDialog()
            }
            
            // Profil Saya
            rowProfilSaya.setOnClickListener {
                showProfileDialog()
            }
            
            // Ubah Kata Sandi
            rowUbahPassword.setOnClickListener {
                showChangePasswordDialog()
            }
            
            // Tentang Aplikasi
            rowTentangAplikasi.setOnClickListener {
                showAboutDialog()
            }
            
            // Logout
            btnLogout.setOnClickListener {
                showLogoutConfirmation()
            }
            
            // Hidden switches listeners for save functionality
            switchNotifyMotion.setOnCheckedChangeListener { _, isChecked ->
                currentSettings = currentSettings?.copy(notifyMotion = isChecked)
            }
            
            switchNotifyAccess.setOnCheckedChangeListener { _, isChecked ->
                currentSettings = currentSettings?.copy(notifyAccess = isChecked)
            }
            
            switchAutoLock.setOnCheckedChangeListener { _, isChecked ->
                currentSettings = currentSettings?.copy(autoLock = isChecked)
            }
            
            btnSave.setOnClickListener {
                saveSettings()
            }
        }
    }
    
    private fun loadSettings() {
        binding.progressBar.visibility = View.VISIBLE
        
        viewLifecycleOwner.lifecycleScope.launch {
            val result = doorRepository.getSettings()
            
            binding.progressBar.visibility = View.GONE
            
            result.fold(
                onSuccess = { settings ->
                    currentSettings = settings
                    updateUI(settings)
                },
                onFailure = {
                    showError("Gagal memuat pengaturan")
                }
            )
        }
    }
    
    private fun updateUI(settings: AppSettings) {
        binding.apply {
            etEspIp.setText(settings.esp32IpAddress)
            etEspPort.setText(settings.esp32Port.toString())
            switchNotifyMotion.isChecked = settings.notifyMotion
            switchNotifyAccess.isChecked = settings.notifyAccess
            switchAutoLock.isChecked = settings.autoLock
            
            // Update sound status text
            tvSuaraStatus.text = if (settings.soundEnabled) {
                getString(R.string.aktif)
            } else {
                getString(R.string.nonaktif)
            }
        }
    }
    
    // ================== DIALOG: Jenis Notifikasi ==================
    private fun showNotificationTypeDialog() {
        val items = arrayOf(
            getString(R.string.notification_motion),
            getString(R.string.notification_access)
        )
        val checkedItems = booleanArrayOf(
            currentSettings?.notifyMotion ?: true,
            currentSettings?.notifyAccess ?: true
        )
        
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.dialog_notification_type))
            .setMultiChoiceItems(items, checkedItems) { _, which, isChecked ->
                checkedItems[which] = isChecked
            }
            .setPositiveButton(getString(R.string.simpan)) { _, _ ->
                currentSettings = currentSettings?.copy(
                    notifyMotion = checkedItems[0],
                    notifyAccess = checkedItems[1]
                )
                binding.switchNotifyMotion.isChecked = checkedItems[0]
                binding.switchNotifyAccess.isChecked = checkedItems[1]
                saveSettings()
            }
            .setNegativeButton(getString(R.string.batal), null)
            .show()
    }
    
    // ================== DIALOG: Suara Peringatan ==================
    private fun showSoundSettingsDialog() {
        val soundOptions = arrayOf(
            getString(R.string.sound_default),
            getString(R.string.sound_bell),
            getString(R.string.sound_alarm),
            getString(R.string.sound_silent)
        )
        val soundValues = arrayOf("default", "bell", "alarm", "silent")
        
        var selectedIndex = soundValues.indexOf(currentSettings?.soundType ?: "default")
        if (selectedIndex < 0) selectedIndex = 0
        
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.dialog_sound_settings))
            .setSingleChoiceItems(soundOptions, selectedIndex) { _, which ->
                selectedIndex = which
            }
            .setPositiveButton(getString(R.string.simpan)) { _, _ ->
                val soundEnabled = soundValues[selectedIndex] != "silent"
                currentSettings = currentSettings?.copy(
                    soundEnabled = soundEnabled,
                    soundType = soundValues[selectedIndex]
                )
                binding.tvSuaraStatus.text = if (soundEnabled) {
                    getString(R.string.aktif)
                } else {
                    getString(R.string.nonaktif)
                }
                saveSettings()
            }
            .setNegativeButton(getString(R.string.batal), null)
            .show()
    }
    
    // ================== DIALOG: Manajemen ESP32 ==================
    private fun showEsp32ManagementDialog() {
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(android.R.layout.simple_list_item_1, null)
        
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 40, 50, 10)
        }
        
        val ipInput = EditText(requireContext()).apply {
            hint = "Alamat IP ESP32"
            setText(currentSettings?.esp32IpAddress ?: "192.168.1.100")
            inputType = InputType.TYPE_CLASS_TEXT
        }
        
        val portInput = EditText(requireContext()).apply {
            hint = "Port"
            setText((currentSettings?.esp32Port ?: 80).toString())
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        
        layout.addView(ipInput)
        layout.addView(portInput)
        
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.dialog_esp32_management))
            .setView(layout)
            .setPositiveButton(getString(R.string.simpan)) { _, _ ->
                val ip = ipInput.text.toString().trim()
                val port = portInput.text.toString().toIntOrNull() ?: 80
                
                if (ip.isNotEmpty()) {
                    currentSettings = currentSettings?.copy(
                        esp32IpAddress = ip,
                        esp32Port = port
                    )
                    binding.etEspIp.setText(ip)
                    binding.etEspPort.setText(port.toString())
                    saveSettings()
                } else {
                    showError("Alamat IP tidak boleh kosong")
                }
            }
            .setNegativeButton(getString(R.string.batal), null)
            .show()
    }
    
    // ================== DIALOG: Profil Saya ==================
    private fun showProfileDialog() {
        val user = FirebaseAuth.getInstance().currentUser
        
        val message = StringBuilder().apply {
            append("${getString(R.string.profile_email)}: ${user?.email ?: "-"}\n\n")
            append("${getString(R.string.profile_name)}: ${user?.displayName ?: user?.email?.substringBefore("@") ?: "-"}\n\n")
            
            user?.metadata?.creationTimestamp?.let { timestamp ->
                val dateFormat = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
                val date = Date(timestamp)
                append("${getString(R.string.profile_created)}: ${dateFormat.format(date)}")
            }
        }
        
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.dialog_profile))
            .setMessage(message.toString())
            .setPositiveButton(getString(R.string.ok), null)
            .show()
    }
    
    // ================== DIALOG: Ubah Kata Sandi ==================
    private fun showChangePasswordDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 40, 50, 10)
        }
        
        val currentPasswordInput = EditText(requireContext()).apply {
            hint = getString(R.string.current_password)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        
        val newPasswordInput = EditText(requireContext()).apply {
            hint = getString(R.string.new_password)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        
        val confirmPasswordInput = EditText(requireContext()).apply {
            hint = getString(R.string.confirm_password)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        
        layout.addView(currentPasswordInput)
        layout.addView(newPasswordInput)
        layout.addView(confirmPasswordInput)
        
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.dialog_change_password))
            .setView(layout)
            .setPositiveButton(getString(R.string.simpan)) { _, _ ->
                val currentPass = currentPasswordInput.text.toString()
                val newPass = newPasswordInput.text.toString()
                val confirmPass = confirmPasswordInput.text.toString()
                
                when {
                    currentPass.isEmpty() || newPass.isEmpty() || confirmPass.isEmpty() -> {
                        showError("Semua field harus diisi")
                    }
                    newPass.length < 6 -> {
                        showError("Password baru minimal 6 karakter")
                    }
                    newPass != confirmPass -> {
                        showError(getString(R.string.password_mismatch))
                    }
                    else -> {
                        changePassword(currentPass, newPass)
                    }
                }
            }
            .setNegativeButton(getString(R.string.batal), null)
            .show()
    }
    
    private fun changePassword(currentPassword: String, newPassword: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val email = user.email ?: return
        
        binding.progressBar.visibility = View.VISIBLE
        
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Re-authenticate user
                val credential = EmailAuthProvider.getCredential(email, currentPassword)
                user.reauthenticate(credential).await()
                
                // Update password
                user.updatePassword(newPassword).await()
                
                binding.progressBar.visibility = View.GONE
                Toast.makeText(context, getString(R.string.password_changed), Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                showError("Gagal mengubah password: ${e.message}")
            }
        }
    }
    
    // ================== DIALOG: Tentang Aplikasi ==================
    private fun showAboutDialog() {
        val message = StringBuilder().apply {
            append("${getString(R.string.app_name)}\n")
            append("${getString(R.string.app_version)}\n\n")
            append("${getString(R.string.about_description)}\n\n")
            append("${getString(R.string.about_developed_by)}\n")
            append(getString(R.string.about_developer_name))
        }
        
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.dialog_about))
            .setMessage(message.toString())
            .setPositiveButton(getString(R.string.ok), null)
            .show()
    }
    
    // ================== Save Settings ==================
    private fun saveSettings() {
        val ipAddress = binding.etEspIp.text.toString().trim()
        val portStr = binding.etEspPort.text.toString().trim()
        
        val port = portStr.toIntOrNull() ?: 80
        
        val settings = currentSettings?.copy(
            esp32IpAddress = if (ipAddress.isNotEmpty()) ipAddress else currentSettings?.esp32IpAddress ?: "192.168.1.100",
            esp32Port = port,
            notifyMotion = binding.switchNotifyMotion.isChecked,
            notifyAccess = binding.switchNotifyAccess.isChecked,
            autoLock = binding.switchAutoLock.isChecked
        ) ?: AppSettings(
            esp32IpAddress = if (ipAddress.isNotEmpty()) ipAddress else "192.168.1.100",
            esp32Port = port,
            notifyMotion = binding.switchNotifyMotion.isChecked,
            notifyAccess = binding.switchNotifyAccess.isChecked,
            autoLock = binding.switchAutoLock.isChecked
        )
        
        binding.apply {
            btnSave.isEnabled = false
            progressBar.visibility = View.VISIBLE
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            val result = doorRepository.saveSettings(settings)
            
            binding.apply {
                btnSave.isEnabled = true
                progressBar.visibility = View.GONE
            }
            
            result.fold(
                onSuccess = {
                    currentSettings = settings
                    // Save to local preferences for notification service
                    settingsPrefs.saveSettings(settings)
                    Toast.makeText(context, getString(R.string.settings_saved), Toast.LENGTH_SHORT).show()
                },
                onFailure = {
                    showError("Gagal menyimpan pengaturan")
                }
            )
        }
    }
    
    private fun showLogoutConfirmation() {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.settings_logout))
            .setMessage(getString(R.string.settings_logout_confirm))
            .setPositiveButton(getString(R.string.yes)) { _, _ ->
                (activity as? MainActivity)?.logout()
            }
            .setNegativeButton(getString(R.string.no), null)
            .show()
    }
    
    private fun showError(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
