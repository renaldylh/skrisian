package com.epsystem.app.ui.logs

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.epsystem.app.data.model.LogEntry
import com.epsystem.app.data.repository.DoorRepository
import com.epsystem.app.databinding.FragmentLogsBinding
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Logs fragment showing access history
 */
class LogsFragment : Fragment() {
    
    private var _binding: FragmentLogsBinding? = null
    private val binding get() = _binding!!
    
    private val doorRepository = DoorRepository()
    private lateinit var logsAdapter: LogsAdapter
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLogsBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        observeLogs()
    }
    
    private fun setupRecyclerView() {
        logsAdapter = LogsAdapter()
        binding.recyclerLogs.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = logsAdapter
        }
        
        binding.swipeRefresh.setOnRefreshListener {
            binding.swipeRefresh.isRefreshing = false
        }
    }
    
    private fun observeLogs() {
        binding.progressBar.visibility = View.VISIBLE
        
        viewLifecycleOwner.lifecycleScope.launch {
            doorRepository.observeLogs(50)
                .catch { e ->
                    binding.progressBar.visibility = View.GONE
                    showError("Gagal memuat riwayat")
                }
                .collect { logs ->
                    binding.progressBar.visibility = View.GONE
                    updateUI(logs)
                }
        }
    }
    
    private fun updateUI(logs: List<LogEntry>) {
        binding.apply {
            if (logs.isEmpty()) {
                recyclerLogs.visibility = View.GONE
                layoutEmpty.visibility = View.VISIBLE
            } else {
                recyclerLogs.visibility = View.VISIBLE
                layoutEmpty.visibility = View.GONE
                logsAdapter.submitList(logs)
            }
        }
    }
    
    private fun showError(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
