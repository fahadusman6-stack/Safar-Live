package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AlNahasEmerald
import com.example.ui.theme.DaewooCobalt
import com.example.ui.theme.FaisalAmber
import com.example.ui.theme.ShalimarCrimson
import com.example.ui.theme.SkywaysCyan

data class CityCoordinate(
    val nameEn: String,
    val nameUr: String,
    val latitude: Double,
    val longitude: Double
)

data class RoutePreset(
    val id: String,
    val routeName: String,
    val originCity: String,
    val destinationCity: String,
    val stops: List<CityCoordinate>
)

data class TransportCompany(
    val id: String,
    val nameEn: String,
    val nameUr: String,
    val shortCode: String,
    val taglineEn: String,
    val taglineUr: String,
    val brandColor: Color,
    val routes: List<RoutePreset>
)

object TransportCatalog {
    val lahore = CityCoordinate("Lahore", "لاہور", 31.5204, 74.3587)
    val thokar = CityCoordinate("Thokar Niaz Baig", "ٹھوکر نیاز بیگ", 31.4712, 74.2421)
    val kallarKahar = CityCoordinate("Kallar Kahar", "کلر کہار", 32.7764, 72.7073)
    val bhera = CityCoordinate("Bhera Interchange", "بھیرہ انٹرچینج", 32.4831, 72.9094)
    val islamabad = CityCoordinate("Islamabad", "اسلام آباد", 33.6844, 73.0479)
    val rawalpindi = CityCoordinate("Rawalpindi", "راولپنڈی", 33.5651, 73.0169)
    val faisalabad = CityCoordinate("Faisalabad", "فیصل آباد", 31.4504, 73.1350)
    val multan = CityCoordinate("Multan", "ملتان", 30.1575, 71.5249)
    val khanewal = CityCoordinate("Khanewal", "خانیوال", 30.3017, 71.9321)
    val gujranwala = CityCoordinate("Gujranwala", "گوجرانوالہ", 32.1877, 74.1945)
    val peshawar = CityCoordinate("Peshawar", "پشاور", 34.0151, 71.5249)
    val bahawalpur = CityCoordinate("Bahawalpur", "بہاولپور", 29.3956, 71.6836)
    val sargodha = CityCoordinate("Sargodha", "سرگودھا", 32.0836, 72.6711)
    val karachi = CityCoordinate("Karachi", "کراچی", 24.8607, 67.0011)
    val hyderabad = CityCoordinate("Hyderabad", "حیدرآباد", 25.3960, 68.3578)
    val sukkur = CityCoordinate("Sukkur", "سکھر", 27.7131, 68.8492)

    val commonRoutes: List<RoutePreset> = listOf(
        RoutePreset(
            id = "lhr_isb",
            routeName = "Lahore -> Islamabad",
            originCity = "Lahore",
            destinationCity = "Islamabad",
            stops = listOf(lahore, thokar, bhera, kallarKahar, rawalpindi, islamabad)
        ),
        RoutePreset(
            id = "isb_lhr",
            routeName = "Islamabad -> Lahore",
            originCity = "Islamabad",
            destinationCity = "Lahore",
            stops = listOf(islamabad, rawalpindi, kallarKahar, bhera, thokar, lahore)
        ),
        RoutePreset(
            id = "lhr_mul",
            routeName = "Lahore -> Multan",
            originCity = "Lahore",
            destinationCity = "Multan",
            stops = listOf(lahore, thokar, khanewal, multan)
        ),
        RoutePreset(
            id = "lhr_fsd",
            routeName = "Lahore -> Faisalabad",
            originCity = "Lahore",
            destinationCity = "Faisalabad",
            stops = listOf(lahore, thokar, faisalabad)
        ),
        RoutePreset(
            id = "rwp_psh",
            routeName = "Rawalpindi -> Peshawar",
            originCity = "Rawalpindi",
            destinationCity = "Peshawar",
            stops = listOf(rawalpindi, islamabad, peshawar)
        ),
        RoutePreset(
            id = "lhr_grw",
            routeName = "Lahore -> Gujranwala",
            originCity = "Lahore",
            destinationCity = "Gujranwala",
            stops = listOf(lahore, gujranwala)
        ),
        RoutePreset(
            id = "mul_bwp",
            routeName = "Multan -> Bahawalpur",
            originCity = "Multan",
            destinationCity = "Bahawalpur",
            stops = listOf(multan, bahawalpur)
        ),
        RoutePreset(
            id = "khi_hyd",
            routeName = "Karachi -> Hyderabad",
            originCity = "Karachi",
            destinationCity = "Hyderabad",
            stops = listOf(karachi, hyderabad)
        ),
        RoutePreset(
            id = "lhr_sgd",
            routeName = "Lahore -> Sargodha",
            originCity = "Lahore",
            destinationCity = "Sargodha",
            stops = listOf(lahore, bhera, sargodha)
        ),
        RoutePreset(
            id = "khi_suk",
            routeName = "Karachi -> Sukkur",
            originCity = "Karachi",
            destinationCity = "Sukkur",
            stops = listOf(karachi, hyderabad, sukkur)
        )
    )

    val companies: List<TransportCompany> = listOf(
        TransportCompany(
            id = "shalimar",
            nameEn = "Shalimar Express",
            nameUr = "شالیمار ایکسپریس",
            shortCode = "SHL",
            taglineEn = "Executive & Business Coaches",
            taglineUr = "ایگزیکٹو اور بزنس کوچ سروس",
            brandColor = ShalimarCrimson,
            routes = listOf(commonRoutes[0], commonRoutes[1], commonRoutes[2], commonRoutes[3], commonRoutes[6])
        ),
        TransportCompany(
            id = "al_nahas",
            nameEn = "Al-Nahas Transport",
            nameUr = "النہس ٹرانسپورٹ",
            shortCode = "ALN",
            taglineEn = "Punjab & Motorway Express",
            taglineUr = "پنجاب اور موٹروے ایکسپریس",
            brandColor = AlNahasEmerald,
            routes = listOf(commonRoutes[0], commonRoutes[1], commonRoutes[3], commonRoutes[5], commonRoutes[8])
        ),
        TransportCompany(
            id = "daewoo",
            nameEn = "Daewoo Express",
            nameUr = "دیوو ایکسپریس",
            shortCode = "DW",
            taglineEn = "Nationwide Luxury Terminals",
            taglineUr = "ملک گیر لگژری ٹرمینل سروس",
            brandColor = DaewooCobalt,
            routes = listOf(commonRoutes[0], commonRoutes[1], commonRoutes[2], commonRoutes[4], commonRoutes[7])
        ),
        TransportCompany(
            id = "skyways",
            nameEn = "Skyways",
            nameUr = "سکائی ویز",
            shortCode = "SKY",
            taglineEn = "Rapid Motorway & GT Road",
            taglineUr = "تیز رفتار موٹروے اور جی ٹی روڈ",
            brandColor = SkywaysCyan,
            routes = listOf(commonRoutes[0], commonRoutes[1], commonRoutes[4], commonRoutes[5], commonRoutes[8])
        ),
        TransportCompany(
            id = "faisal_movers",
            nameEn = "Faisal Movers",
            nameUr = "فیصل موورز",
            shortCode = "FM",
            taglineEn = "Intercity Super Highway",
            taglineUr = "انٹرسٹی سپر ہائی وے سروس",
            brandColor = FaisalAmber,
            routes = listOf(commonRoutes[0], commonRoutes[2], commonRoutes[6], commonRoutes[7], commonRoutes[9])
        )
    )

    fun findCompany(id: String): TransportCompany {
        return companies.firstOrNull { it.id == id } ?: companies.first()
    }

    fun findRoute(routeName: String): RoutePreset? {
        return commonRoutes.firstOrNull { it.routeName.equals(routeName, ignoreCase = true) }
    }
}
