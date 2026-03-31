package com.roxana.app.ui.dashboard.fragments

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.roxana.app.R
import com.roxana.app.databinding.FragmentHistoryBinding
import com.roxana.app.ui.animation.playScreenEnterAnimation

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.root.playScreenEnterAnimation()
        
        setupChart()
        setupTimeRangeToggle()
        loadWeekData()
    }
    
    private fun setupChart() {
        binding.lineChart.apply {
            description.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(false)
            setPinchZoom(false)
            setDrawGridBackground(false)
            
            // Estilo del eje X
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                textColor = Color.GRAY
                textSize = 10f
                granularity = 1f
            }
            
            // Estilo del eje Y izquierdo
            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.LTGRAY
                textColor = Color.GRAY
                textSize = 10f
                axisMinimum = 40f
                axisMaximum = 120f
            }
            
            // Ocultar eje Y derecho
            axisRight.isEnabled = false
            
            // Leyenda
            legend.isEnabled = true
            legend.textSize = 12f
        }
    }
    
    private fun setupTimeRangeToggle() {
        binding.toggleTimeRange.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                when (checkedId) {
                    R.id.btnToday -> loadTodayData()
                    R.id.btnWeek -> loadWeekData()
                    R.id.btnMonth -> loadMonthData()
                }
            }
        }
    }
    
    private fun loadTodayData() {
        // Datos simulados de hoy (cada hora)
        val entries = listOf(
            Entry(0f, 72f), Entry(1f, 75f), Entry(2f, 73f), Entry(3f, 70f),
            Entry(4f, 68f), Entry(5f, 71f), Entry(6f, 85f), Entry(7f, 88f),
            Entry(8f, 82f), Entry(9f, 78f), Entry(10f, 80f), Entry(11f, 76f),
            Entry(12f, 74f), Entry(13f, 77f), Entry(14f, 79f), Entry(15f, 82f),
            Entry(16f, 85f), Entry(17f, 90f), Entry(18f, 87f), Entry(19f, 83f),
            Entry(20f, 78f), Entry(21f, 75f), Entry(22f, 72f), Entry(23f, 70f)
        )
        
        binding.lineChart.xAxis.valueFormatter = object : ValueFormatter() {
            override fun getFormattedValue(value: Float): String {
                return "${value.toInt()}h"
            }
        }
        
        updateChart(entries, "Frecuencia Cardíaca (Hoy)")
    }
    
    private fun loadWeekData() {
        // Datos simulados de la semana
        val entries = listOf(
            Entry(0f, 72f),  // Lunes
            Entry(1f, 75f),  // Martes
            Entry(2f, 70f),  // Miércoles
            Entry(3f, 78f),  // Jueves
            Entry(4f, 76f),  // Viernes
            Entry(5f, 80f),  // Sábado
            Entry(6f, 74f)   // Domingo
        )
        
        val days = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
        binding.lineChart.xAxis.valueFormatter = object : ValueFormatter() {
            override fun getFormattedValue(value: Float): String {
                return days.getOrNull(value.toInt()) ?: ""
            }
        }
        
        updateChart(entries, "Frecuencia Cardíaca (Semana)")
    }
    
    private fun loadMonthData() {
        // Datos simulados del mes (por semanas)
        val entries = listOf(
            Entry(0f, 73f),   // Semana 1
            Entry(1f, 75f),   // Semana 2
            Entry(2f, 72f),   // Semana 3
            Entry(3f, 76f)    // Semana 4
        )
        
        binding.lineChart.xAxis.valueFormatter = object : ValueFormatter() {
            override fun getFormattedValue(value: Float): String {
                return "Sem ${value.toInt() + 1}"
            }
        }
        
        updateChart(entries, "Frecuencia Cardíaca (Mes)")
    }
    
    private fun updateChart(entries: List<Entry>, label: String) {
        val dataSet = LineDataSet(entries, label).apply {
            color = Color.parseColor("#0066FF")
            setCircleColor(Color.parseColor("#0066FF"))
            lineWidth = 2.5f
            circleRadius = 4f
            setDrawCircleHole(true)
            circleHoleRadius = 2f
            valueTextSize = 9f
            setDrawFilled(true)
            fillColor = Color.parseColor("#4D94FF")
            fillAlpha = 50
            mode = LineDataSet.Mode.CUBIC_BEZIER
            cubicIntensity = 0.2f
        }
        
        binding.lineChart.data = LineData(dataSet)
        binding.lineChart.animateX(800)
        binding.lineChart.invalidate()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}