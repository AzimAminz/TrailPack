package com.trailpack.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.trailpack.app.R
import com.trailpack.app.data.model.GearCategory
import com.trailpack.app.data.repository.WeatherInfo
import com.trailpack.app.ui.cart.CartActivity
import com.trailpack.app.ui.common.CampsitePicker
import com.trailpack.app.ui.detail.GearDetailActivity
import com.trailpack.app.ui.places.NearbyMapActivity
import com.trailpack.app.prefs.SessionManager
import com.trailpack.app.util.Format
import com.trailpack.app.util.WeatherHelper
import com.trailpack.app.util.applySystemBarsPadding

class HomeFragment : Fragment() {

    private val viewModel: HomeViewModel by viewModels()
    private lateinit var adapter: GearAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // The orange header goes behind the status bar
        view.findViewById<View>(R.id.header).applySystemBarsPadding(bottom = false)

        // Give the strip the same height as the status bar
        val strip = view.findViewById<View>(R.id.statusBarStrip)
        ViewCompat.setOnApplyWindowInsetsListener(strip) { v, insets ->
            v.layoutParams.height = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            v.requestLayout()
            insets
        }

        setupHeader(view)
        setupWeather(view)
        setupSearchAndChips(view)
        setupGearList(view)
    }

    // ----- Step 1: greeting and bag button -----
    private fun setupHeader(view: View) {
        val firstName = viewModel.userName.split(" ").firstOrNull() ?: ""
        view.findViewById<TextView>(R.id.tvGreeting).text = "Hi, $firstName"

        view.findViewById<View>(R.id.btnBag).setOnClickListener {
            startActivity(Intent(requireContext(), CartActivity::class.java))
        }

        val tvBagCount = view.findViewById<TextView>(R.id.tvBagCount)
        viewModel.bagCount.observe(viewLifecycleOwner) { count ->
            tvBagCount.visibility = if (count > 0) View.VISIBLE else View.GONE
            tvBagCount.text = if (count > 9) "9+" else count.toString()
        }
    }

    // ----- Step 2: weather card from the API -----
    private fun setupWeather(view: View) {
        val tvCampsite = view.findViewById<TextView>(R.id.tvCampsite)
        val loading = view.findViewById<View>(R.id.weatherLoading)
        val error = view.findViewById<View>(R.id.weatherError)
        val content = view.findViewById<View>(R.id.weatherContent)
        val tvLoading = view.findViewById<TextView>(R.id.tvWeatherLoading)

        view.findViewById<View>(R.id.btnCampsite).setOnClickListener {
            CampsitePicker.show(requireContext(), viewModel.campsite) { picked ->
                viewModel.chooseCampsite(picked)
            }
        }
        view.findViewById<MaterialButton>(R.id.btnRetryWeather).setOnClickListener {
            viewModel.loadWeather()
        }

        viewModel.weather.observe(viewLifecycleOwner) { state ->
            loading.visibility = if (state is WeatherState.Loading) View.VISIBLE else View.GONE
            error.visibility = if (state is WeatherState.Error) View.VISIBLE else View.GONE
            content.visibility = if (state is WeatherState.Success) View.VISIBLE else View.GONE

            when (state) {
                is WeatherState.Loading -> {
                    tvCampsite.text = state.campsite.fullName
                    tvLoading.text = "Checking the sky over ${state.campsite.name}…"
                }
                is WeatherState.Success -> {
                    tvCampsite.text = state.info.campsite.fullName
                    showWeather(view, state.info)
                }
                is WeatherState.Error -> tvCampsite.text = state.campsite.fullName
            }
        }
    }

    private fun showWeather(view: View, info: WeatherInfo) {
        view.findViewById<ImageView>(R.id.ivWeatherIcon).setImageResource(WeatherHelper.iconFor(info.weatherCode))
        view.findViewById<TextView>(R.id.tvTemp).text = "${info.temperature}°"
        view.findViewById<TextView>(R.id.tvCondition).text = WeatherHelper.describe(info.weatherCode)
        view.findViewById<TextView>(R.id.tvWeatherMeta).text =
            "Humidity ${info.humidity}%\nWind ${info.windSpeed} km/h"

        // The tip looks at the wettest of the next 3 days
        val nextDays = info.days.take(3)
        val wettest = nextDays.maxByOrNull { it.rainChance }
        val hottest = nextDays.maxOfOrNull { it.maxTemp } ?: info.temperature
        val tvTip = view.findViewById<TextView>(R.id.tvTip)
        if (wettest != null && wettest.rainChance >= 40) {
            tvTip.text = "${Format.dayName(wettest.date)}: ${wettest.rainChance}% chance of rain. " +
                WeatherHelper.campTip(wettest.rainChance, hottest)
        } else {
            tvTip.text = WeatherHelper.campTip(wettest?.rainChance ?: 0, hottest)
        }

        // Five small day columns
        val llForecast = view.findViewById<LinearLayout>(R.id.llForecast)
        llForecast.removeAllViews()
        for ((index, day) in info.days.take(5).withIndex()) {
            val dayView = layoutInflater.inflate(R.layout.item_forecast_day, llForecast, false)
            dayView.findViewById<TextView>(R.id.tvDay).text = if (index == 0) "Today" else Format.dayName(day.date)
            dayView.findViewById<ImageView>(R.id.ivDayIcon).setImageResource(WeatherHelper.iconFor(day.weatherCode))
            dayView.findViewById<TextView>(R.id.tvDayTemp).text = "${day.maxTemp}°"
            dayView.findViewById<TextView>(R.id.tvDayRain).text = "${day.rainChance}%"
            llForecast.addView(dayView)
        }
    }

    // ----- Step 3: search box and category chips -----
    private fun setupSearchAndChips(view: View) {
        view.findViewById<EditText>(R.id.etSearch).doAfterTextChanged { text ->
            viewModel.setSearch(text.toString().trim())
        }

        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroup)
        for (category in GearCategory.list) {
            val chip = Chip(requireContext())
            chip.text = category
            chip.isCheckable = true
            chip.id = View.generateViewId()
            chip.isChecked = category == viewModel.getCategory()
            chip.setOnClickListener { viewModel.setCategory(category) }
            chipGroup.addView(chip)
        }
    }

    // ----- Step 4: the gear grid -----
    private fun setupGearList(view: View) {
        val rvGear = view.findViewById<RecyclerView>(R.id.rvGear)
        val tvEmpty = view.findViewById<TextView>(R.id.tvEmpty)
        val tvCount = view.findViewById<TextView>(R.id.tvGearCount)

        adapter = GearAdapter { gear ->
            val intent = Intent(requireContext(), GearDetailActivity::class.java)
            intent.putExtra(GearDetailActivity.EXTRA_GEAR_ID, gear.id)
            startActivity(intent)
        }
        rvGear.layoutManager = GridLayoutManager(requireContext(), 2)
        rvGear.adapter = adapter

        view.findViewById<View>(R.id.btnMap).setOnClickListener {
            startActivity(Intent(requireContext(), NearbyMapActivity::class.java))
        }

        viewModel.gearList.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            tvCount.text = Format.items(list.size)
            tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    // The user may have shared their location on the map screen, so check again
    override fun onResume() {
        super.onResume()
        if (::adapter.isInitialized) adapter.userPoint = SessionManager(requireContext()).getLastLocation()
    }
}
