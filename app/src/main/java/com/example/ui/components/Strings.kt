package com.example.ui.components

import com.example.model.SeatStatus
import com.example.model.TripStatus

data class AppCopy(
    val isUrdu: Boolean
) {
    val appTitle = if (isUrdu) "سفر لائیو" else "Safar Live"
    val companiesTab = if (isUrdu) "کمپنیاں" else "Companies"
    val liveMapTab = if (isUrdu) "لائیو میپ" else "Live Map"
    val driverTab = if (isUrdu) "ڈرائیور" else "Driver"

    val dashboardHeroTitle = if (isUrdu) "بس کمپنی منتخب کریں" else "Select Bus Company"
    val dashboardHeroSubtitle = if (isUrdu) {
        "اپنی پسندیدہ ٹرانسپورٹ کمپنی پر کلک کر کے روڈ پر چلتی بسوں کی لائیو لوکیشن دیکھیں۔"
    } else {
        "Tap any transport company to see live buses moving on the road in real time."
    }
    val totalLiveBusesLabel = if (isUrdu) "روڈ پر لائیو بسیں" else "Live Buses on Road"
    val savedRoutesTitle = if (isUrdu) "محفوظ روٹس" else "Saved Routes"
    val allCompaniesLabel = if (isUrdu) "تمام ٹرانسپورٹ کمپنیاں" else "Transport Companies"
    val liveBadge = if (isUrdu) "لائیو" else "LIVE"
    val pausedBadge = if (isUrdu) "وقفہ" else "PAUSED"
    val offlineNone = if (isUrdu) "کوئی لائیو بس نہیں" else "No live buses"
    val busesRunningSuffix = if (isUrdu) "لائیو بسیں" else "live"
    val searchPlaceholder = if (isUrdu) "کمپنی یا شہر تلاش کریں..." else "Search company or city..."

    val trackOnMap = if (isUrdu) "میپ پر دیکھیں" else "Track on Map"
    val nextStopLabel = if (isUrdu) "اگلا اسٹاپ" else "Next Stop"
    val speedLabel = if (isUrdu) "رفتار" else "Speed"
    val etaLabel = if (isUrdu) "آمد" else "ETA"
    val updatedLabel = if (isUrdu) "اپڈیٹ" else "Updated"
    val bookmarkRoute = if (isUrdu) "روٹ محفوظ کریں" else "Save Route"

    val noCompanyBusesTitle = if (isUrdu) "ابھی اس کمپنی کی کوئی بس لائیو نہیں" else "No live buses broadcasting right now"
    val noCompanyBusesBody = if (isUrdu) {
        "جب اس کمپنی کا ڈرائیور گاڑی میں بیٹھ کر لوکیشن شیئر کرے گا تو بس یہاں اور میپ پر نظر آئے گی۔"
    } else {
        "When a driver from this company starts sharing location, their bus will appear here and move on the map."
    }
    val startAsDriverCta = if (isUrdu) "ڈرائیور موڈ کھولیں" else "Share Location as Driver"

    val driverTitle = if (isUrdu) "ڈرائیور لوکیشن شیئرنگ" else "Driver Live Broadcast"
    val driverSubtitle = if (isUrdu) {
        "گاڑی میں بیٹھتے ہی اپنی کمپنی، بس نمبر اور روٹ منتخب کر کے لوکیشن آن کریں تاکہ مسافر بروقت پہنچ سکیں۔"
    } else {
        "Select your company, bus number, and route to share your real-time GPS location with waiting passengers."
    }
    val selectCompanyLabel = if (isUrdu) "ٹرانسپورٹ کمپنی" else "Transport Company"
    val busNumberLabel = if (isUrdu) "بس نمبر (مثلاً SHL-402)" else "Bus Number (e.g. SHL-402)"
    val routeLabel = if (isUrdu) "روٹ منتخب کریں" else "Select Route"
    val seatsLabel = if (isUrdu) "سیٹوں کی صورتحال" else "Seat Availability"
    val startBroadcastBtn = if (isUrdu) "لائیو لوکیشن شیئر کریں" else "Start Live Location Sharing"
    val broadcastingActiveTitle = if (isUrdu) "آپ کی لوکیشن لائیو ہے" else "Live GPS Broadcast Active"
    val pingGpsNowBtn = if (isUrdu) "ابھی GPS اپڈیٹ کریں" else "Ping GPS Now"
    val pauseTripBtn = if (isUrdu) "وقفہ کریں" else "Pause"
    val resumeTripBtn = if (isUrdu) "دوبارہ شروع کریں" else "Resume"
    val endTripBtn = if (isUrdu) "سفر ختم کریں" else "End Trip"
    val updateStopBtn = if (isUrdu) "اسٹاپ اور سیٹ اپڈیٹ کریں" else "Update Stop & Seats"
    val locationPermNeeded = if (isUrdu) {
        "لوکیشن شیئر کرنے کے لیے GPS اجازت درکار ہے۔"
    } else {
        "Location permission is needed to broadcast your live bus GPS."
    }

    val signInTitle = if (isUrdu) "سفر لائیو میں خوش آمدید" else "Welcome to Safar Live"
    val signInSubtitle = if (isUrdu) {
        "شالیمار، النہس، دیوو، سکائی ویز اور دیگر بسوں کی لائیو لوکیشن دیکھیں یا بطور ڈرائیور اپنی بس کی لوکیشن شیئر کریں۔"
    } else {
        "Track live intercity buses from Shalimar, Al-Nahas, Daewoo, Skyways & more—or broadcast your bus GPS as a driver."
    }
    val signInButtonLabel = if (isUrdu) "گوگل سے سائن ان کریں" else "Sign in with Google"

    fun seatLabel(status: SeatStatus): String = when (status) {
        SeatStatus.AVAILABLE -> if (isUrdu) "سیٹیں دستیاب ہیں" else "Seats Available"
        SeatStatus.LIMITED -> if (isUrdu) "چند سیٹیں باقی" else "Limited Seats"
        SeatStatus.FULL -> if (isUrdu) "بس مکمل بھری ہے" else "Bus Full"
    }

    fun tripStatusLabel(status: TripStatus): String = when (status) {
        TripStatus.ACTIVE -> liveBadge
        TripStatus.PAUSED -> pausedBadge
        TripStatus.ENDED -> if (isUrdu) "ختم" else "Ended"
    }
}
