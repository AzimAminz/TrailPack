package com.trailpack.app.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.trailpack.app.BuildConfig
import com.trailpack.app.R
import com.trailpack.app.data.local.PhotoCredits
import com.trailpack.app.data.local.SeedData
import com.trailpack.app.ui.auth.LoginActivity
import com.trailpack.app.ui.common.CampsitePicker
import com.trailpack.app.util.Format
import com.trailpack.app.util.applySystemBarsPadding
import com.trailpack.app.work.ReminderScheduler

class ProfileFragment : Fragment() {

    private val viewModel: ProfileViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_profile, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.profileRoot).applySystemBarsPadding(bottom = false)

        showUser(view)
        showStats(view)
        buildSettings(view)

        view.findViewById<MaterialButton>(R.id.btnEdit).setOnClickListener {
            startActivity(Intent(requireContext(), EditProfileActivity::class.java))
        }
        view.findViewById<MaterialButton>(R.id.btnLogout).setOnClickListener { confirmLogout() }
        view.findViewById<TextView>(R.id.tvVersion).text = "TrailPack ${BuildConfig.VERSION_NAME}"
    }

    private fun showUser(view: View) {
        viewModel.user.observe(viewLifecycleOwner) { user ->
            if (user == null) return@observe
            view.findViewById<TextView>(R.id.tvName).text = user.fullName
            view.findViewById<TextView>(R.id.tvEmail).text = user.email
            view.findViewById<TextView>(R.id.tvPhone).text = user.phone

            view.findViewById<TextView>(R.id.tvInitials).text = Format.initials(user.fullName)
        }
    }

    private fun showStats(view: View) {
        val llStats = view.findViewById<LinearLayout>(R.id.llStats)
        viewModel.rentals.observe(viewLifecycleOwner) { rentals ->
            val trips = viewModel.countedTrips(rentals)
            val stats = listOf(
                Pair(getString(R.string.trips_count), trips.size.toString()),
                Pair(getString(R.string.nights_out), trips.sumOf { it.nights }.toString()),
                Pair(getString(R.string.spent), Format.money(trips.sumOf { it.rentalTotal }))
            )
            llStats.removeAllViews()
            for ((label, value) in stats) {
                val cell = layoutInflater.inflate(R.layout.view_spec_cell, llStats, false)
                cell.findViewById<TextView>(R.id.tvSpecLabel).text = label
                cell.findViewById<TextView>(R.id.tvSpecValue).apply {
                    text = value
                    textSize = 20f
                }
                llStats.addView(cell)
            }
        }
    }

    // Each setting row is the same small layout with a different icon and action
    private fun buildSettings(view: View) {
        val llSettings = view.findViewById<LinearLayout>(R.id.llSettings)
        llSettings.removeAllViews()
        val session = viewModel.session

        // 1. Reminders on / off (saved in SharedPreferences)
        val reminderRow = addRow(llSettings, R.drawable.ic_notifications, getString(R.string.return_reminders),
            getString(R.string.return_reminders_desc))
        val switch = reminderRow.findViewById<MaterialSwitch>(R.id.switchRow)
        switch.visibility = View.VISIBLE
        reminderRow.findViewById<View>(R.id.ivChevron).visibility = View.GONE
        switch.isChecked = session.isRemindersOn()
        switch.setOnCheckedChangeListener { _, isChecked -> session.setRemindersOn(isChecked) }
        reminderRow.setOnClickListener { switch.toggle() }

        // 2. Favourite campsite (saved in SharedPreferences, used by Home and Checkout)
        val campsiteRow = addRow(llSettings, R.drawable.ic_location_on, getString(R.string.favourite_campsite),
            SeedData.findCampsite(session.getFavouriteCampsite()).fullName)
        campsiteRow.setOnClickListener {
            CampsitePicker.show(requireContext(), SeedData.findCampsite(session.getFavouriteCampsite())) { picked ->
                session.setFavouriteCampsite(picked.name)
                campsiteRow.findViewById<TextView>(R.id.tvRowSubtitle).text = picked.fullName
            }
        }

        // 3. Test the background reminder (WorkManager)
        val testRow = addRow(llSettings, R.drawable.ic_schedule, getString(R.string.test_reminder),
            getString(R.string.test_reminder_desc))
        testRow.setOnClickListener {
            if (!session.isRemindersOn()) {
                Toast.makeText(requireContext(), "Turn on return reminders first", Toast.LENGTH_SHORT).show()
            } else {
                ReminderScheduler.sendTestReminder(requireContext())
                Toast.makeText(requireContext(), "Reminder on its way. You can close the app.", Toast.LENGTH_SHORT).show()
            }
        }

        // 4. Photo credits
        addRow(llSettings, R.drawable.ic_photo_library, getString(R.string.photo_credits), null)
            .setOnClickListener {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.photo_credits)
                    .setMessage(PhotoCredits.list.joinToString("\n\n"))
                    .setPositiveButton(R.string.close, null)
                    .show()
            }

        // 5. About
        addRow(llSettings, R.drawable.ic_info, getString(R.string.about_app), null)
            .setOnClickListener {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.about_app)
                    .setMessage(
                        "Rent tents, sleeping gear, stoves and camp chairs by the night " +
                            "from other campers, or list your own gear and earn from it.\n\n" +
                            "Weather data by Open-Meteo.com\nVersion ${BuildConfig.VERSION_NAME}"
                    )
                    .setPositiveButton(R.string.close, null)
                    .show()
            }
    }

    private fun addRow(parent: LinearLayout, icon: Int, title: String, subtitle: String?): View {
        val row = layoutInflater.inflate(R.layout.view_setting_row, parent, false)
        row.findViewById<ImageView>(R.id.ivRowIcon).setImageResource(icon)
        row.findViewById<TextView>(R.id.tvRowTitle).text = title
        val tvSubtitle = row.findViewById<TextView>(R.id.tvRowSubtitle)
        if (subtitle != null) {
            tvSubtitle.text = subtitle
            tvSubtitle.visibility = View.VISIBLE
        }
        parent.addView(row)
        return row
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.log_out_confirm)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.log_out) { _, _ ->
                viewModel.session.logout()
                val intent = Intent(requireContext(), LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
            }
            .show()
    }
}
