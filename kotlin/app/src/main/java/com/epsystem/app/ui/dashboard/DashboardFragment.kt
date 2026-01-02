package com.epsystem.app.ui.dashboard

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.epsystem.app.R
import com.epsystem.app.data.model.DoorStatus
import com.epsystem.app.data.repository.DoorRepository
import com.epsystem.app.databinding.FragmentDashboardBinding
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * Dashboard fragment showing door status, camera feed, and lock controls
 */
class DashboardFragment : Fragment() {
    
    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    
    private val doorRepository = DoorRepository()
    private var currentStatus: DoorStatus? = null
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupViews()
        observeDoorStatus()
        setupCameraFeed()
    }
    
    private fun setupViews() {
        binding.apply {
            btnLock.setOnClickListener {
                lockDoor()
            }
            
            btnUnlock.setOnClickListener {
                unlockDoor()
            }
            
            swipeRefresh.setOnRefreshListener {
                refreshData()
            }
            
            btnRefreshCamera.setOnClickListener {
                setupCameraFeed()
            }
        }
    }
    
    private fun observeDoorStatus() {
        viewLifecycleOwner.lifecycleScope.launch {
            doorRepository.observeDoorStatus()
                .catch { e ->
                    showError("Gagal memuat status pintu")
                }
                .collect { status ->
                    currentStatus = status
                    updateStatusUI(status)
                }
        }
    }
    
    private fun updateStatusUI(status: DoorStatus) {
        binding.apply {
            // Update status indicator
            if (status.isLocked) {
                tvDoorStatus.text = getString(R.string.door_locked)
                tvDoorStatus.setTextColor(resources.getColor(R.color.door_locked, null))
                ivStatusIcon.setImageResource(R.drawable.ic_lock_closed)
                ivStatusIcon.setColorFilter(resources.getColor(R.color.door_locked, null))
                cardStatus.setCardBackgroundColor(resources.getColor(R.color.door_locked_bg, null))
            } else {
                tvDoorStatus.text = getString(R.string.door_unlocked)
                tvDoorStatus.setTextColor(resources.getColor(R.color.door_unlocked, null))
                ivStatusIcon.setImageResource(R.drawable.ic_lock_open)
                ivStatusIcon.setColorFilter(resources.getColor(R.color.door_unlocked, null))
                cardStatus.setCardBackgroundColor(resources.getColor(R.color.door_unlocked_bg, null))
            }
            
            // Update online status
            if (status.isOnline) {
                tvOnlineStatus.text = "Online"
                tvOnlineStatus.setTextColor(resources.getColor(R.color.success, null))
                indicatorOnline.setBackgroundResource(R.drawable.indicator_online)
            } else {
                tvOnlineStatus.text = "Offline"
                tvOnlineStatus.setTextColor(resources.getColor(R.color.error, null))
                indicatorOnline.setBackgroundResource(R.drawable.indicator_offline)
            }
            
            // Update last activity
            val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
            tvLastActivity.text = "Terakhir diperbarui: ${dateFormat.format(Date(status.lastUpdated))}"
            
            // Update button states
            btnLock.isEnabled = !status.isLocked
            btnUnlock.isEnabled = status.isLocked
        }
    }
    
    @SuppressLint("SetJavaScriptEnabled")
    private fun setupCameraFeed() {
        binding.apply {
            progressCamera.visibility = View.VISIBLE
            tvCameraError.visibility = View.GONE
            
            // Load camera settings and setup WebView
            viewLifecycleOwner.lifecycleScope.launch {
                val result = doorRepository.getSettings()
                result.fold(
                    onSuccess = { settings ->
                        val streamUrl = settings.getCameraStreamUrl()
                        
                        webViewCamera.apply {
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    progressCamera.visibility = View.GONE
                                }
                                
                                override fun onReceivedError(
                                    view: WebView?,
                                    errorCode: Int,
                                    description: String?,
                                    failingUrl: String?
                                ) {
                                    progressCamera.visibility = View.GONE
                                    tvCameraError.visibility = View.VISIBLE
                                    tvCameraError.text = getString(R.string.camera_error)
                                }
                            }
                            
                            this.settings.apply {
                                javaScriptEnabled = true
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                cacheMode = WebSettings.LOAD_NO_CACHE
                            }
                            
                            loadUrl(streamUrl)
                        }
                    },
                    onFailure = {
                        progressCamera.visibility = View.GONE
                        tvCameraError.visibility = View.VISIBLE
                        tvCameraError.text = getString(R.string.camera_error)
                    }
                )
            }
        }
    }
    
    private fun lockDoor() {
        binding.apply {
            btnLock.isEnabled = false
            progressLock.visibility = View.VISIBLE
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            val result = doorRepository.lockDoor()
            
            binding.apply {
                progressLock.visibility = View.GONE
            }
            
            result.fold(
                onSuccess = {
                    Toast.makeText(context, "Pintu berhasil dikunci", Toast.LENGTH_SHORT).show()
                },
                onFailure = {
                    binding.btnLock.isEnabled = true
                    showError("Gagal mengunci pintu")
                }
            )
        }
    }
    
    private fun unlockDoor() {
        binding.apply {
            btnUnlock.isEnabled = false
            progressUnlock.visibility = View.VISIBLE
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            val result = doorRepository.unlockDoor()
            
            binding.apply {
                progressUnlock.visibility = View.GONE
            }
            
            result.fold(
                onSuccess = {
                    Toast.makeText(context, "Pintu berhasil dibuka", Toast.LENGTH_SHORT).show()
                },
                onFailure = {
                    binding.btnUnlock.isEnabled = true
                    showError("Gagal membuka pintu")
                }
            )
        }
    }
    
    private fun refreshData() {
        setupCameraFeed()
        binding.swipeRefresh.isRefreshing = false
    }
    
    private fun showError(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        binding.webViewCamera.destroy()
        _binding = null
    }
}
