package com.monii.moneycalendar.util

import android.content.Context
import android.location.Geocoder
import com.monii.moneycalendar.domain.model.TransactionCategory
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class ResolvedLocationExpense(
    val latitude: Double,
    val longitude: Double,
    val placeName: String?,
    val addressLine: String?,
    val inferredCategory: TransactionCategory?,
    val confidenceDistanceMeters: Int? = null,
    val source: String = "gps", // "overpass" | "nominatim" | "geocoder" | "cache"
    val fullAddress: String? = null
) {
    val bestLabel: String?
        get() = placeName?.takeIf { it.isNotBlank() }
            ?: fullAddress?.takeIf { it.isNotBlank() }
            ?: addressLine?.takeIf { it.isNotBlank() }

    val exactAddress: String?
        get() = fullAddress?.takeIf { it.isNotBlank() }
            ?: addressLine?.takeIf { it.isNotBlank() }

    val isHighConfidenceVenue: Boolean
        get() = inferredCategory != null &&
            inferredCategory != TransactionCategory.OTHER &&
            (confidenceDistanceMeters == null || confidenceDistanceMeters <= 95)
}

/**
 * Resolves GPS coordinates into a human-friendly Vietnamese place name and
 * infers the most likely [TransactionCategory] using:
 *  1. Cached nearby lookup (~55m grid, 24h TTL) to save battery & respect rate limits.
 *  2. OpenStreetMap Overpass API nearby POI lookup (~85m radius, ranked by nearest distance).
 *  3. OpenStreetMap Nominatim reverse geocoding (zoom=18, vi-VN).
 *  4. Offline/system Android Geocoder fallback.
 *
 * Pure standard-library networking with short timeouts; never throws to callers.
 */
object LocationExpenseResolver {
    private const val CACHE_PREFS = "tally_poi_cache"
    private const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L
    private const val USER_AGENT = "Tally-MoneyCalendar-Android/1.5"
    private const val CONNECT_TIMEOUT_MS = 3_000
    private const val READ_TIMEOUT_MS = 3_500

    fun resolveBlocking(context: Context, lat: Double, lng: Double): ResolvedLocationExpense {
        val cacheKey = gridKey(lat, lng)
        readCache(context, cacheKey, lat, lng)?.let { return it }

        // 1. Overpass API: nearest commercial venue within 45m first, expanding to 100m
        val overpassResult = queryOverpassNearestPoi(lat, lng, radiusMeters = 45)
            ?: queryOverpassNearestPoi(lat, lng, radiusMeters = 100)

        // 2. Nominatim reverse geocoding: crisp Vietnamese house number + street + ward + district
        val nominatimResult = queryNominatimReverse(lat, lng)
        if (overpassResult != null || nominatimResult != null) {
            val merged = ResolvedLocationExpense(
                latitude = lat,
                longitude = lng,
                placeName = overpassResult?.placeName ?: nominatimResult?.placeName,
                addressLine = nominatimResult?.addressLine ?: overpassResult?.addressLine,
                inferredCategory = overpassResult?.inferredCategory ?: nominatimResult?.inferredCategory,
                confidenceDistanceMeters = overpassResult?.confidenceDistanceMeters
                    ?: nominatimResult?.confidenceDistanceMeters,
                source = when {
                    overpassResult != null -> "overpass"
                    else -> "nominatim"
                },
                fullAddress = nominatimResult?.fullAddress ?: overpassResult?.addressLine
            )
            if (merged.bestLabel != null) {
                writeCache(context, cacheKey, merged)
                return merged
            }
        }

        // 3. Fallback to Android system Geocoder
        val (shortAddr, fullAddr) = resolveWithAndroidGeocoder(context, lat, lng)
        val fallback = ResolvedLocationExpense(
            latitude = lat,
            longitude = lng,
            placeName = overpassResult?.placeName,
            addressLine = shortAddr,
            inferredCategory = overpassResult?.inferredCategory
                ?: fullAddr?.let { inferCategoryFromText(it) }
                ?: shortAddr?.let { inferCategoryFromText(it) },
            confidenceDistanceMeters = overpassResult?.confidenceDistanceMeters,
            source = "geocoder",
            fullAddress = fullAddr ?: shortAddr
        )
        if (fallback.bestLabel != null) {
            writeCache(context, cacheKey, fallback)
        }
        return fallback
    }

    private fun queryOverpassNearestPoi(
        lat: Double,
        lng: Double,
        radiusMeters: Int = 90
    ): ResolvedLocationExpense? {
        return runCatching {
            val query = """
                [out:json][timeout:4];
                (
                  node(around:$radiusMeters,$lat,$lng)["amenity"]["name"];
                  node(around:$radiusMeters,$lat,$lng)["shop"]["name"];
                  node(around:$radiusMeters,$lat,$lng)["leisure"]["name"];
                  node(around:$radiusMeters,$lat,$lng)["healthcare"]["name"];
                  way(around:$radiusMeters,$lat,$lng)["amenity"]["name"];
                  way(around:$radiusMeters,$lat,$lng)["shop"]["name"];
                  way(around:$radiusMeters,$lat,$lng)["leisure"]["name"];
                );
                out center 18;
            """.trimIndent()
            val encoded = URLEncoder.encode(query, "UTF-8")
            val body = httpGet("https://overpass-api.de/api/interpreter?data=$encoded")
                ?: return@runCatching null
            val elements = JSONObject(body).optJSONArray("elements") ?: return@runCatching null

            var bestName: String? = null
            var bestCategory: TransactionCategory? = null
            var bestDist = Double.MAX_VALUE
            var bestAddr: String? = null

            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val tags = el.optJSONObject("tags") ?: continue
                val name = tags.optString("name", "").trim()
                if (name.length < 2) continue

                val elLat = if (el.has("lat")) el.optDouble("lat")
                else el.optJSONObject("center")?.optDouble("lat") ?: continue
                val elLng = if (el.has("lon")) el.optDouble("lon")
                else el.optJSONObject("center")?.optDouble("lon") ?: continue

                val amenity = tags.optString("amenity", "")
                val shop = tags.optString("shop", "")
                val leisure = tags.optString("leisure", "")
                val healthcare = tags.optString("healthcare", "")
                val cuisine = tags.optString("cuisine", "")

                val cat = mapOsmTagsToCategory(
                    amenity = amenity,
                    shop = shop,
                    leisure = leisure,
                    healthcare = healthcare,
                    cuisine = cuisine,
                    name = name
                )
                // Prefer recognizable spending venues over generic benches/ATMs
                if (cat == null) continue

                val dist = haversineMeters(lat, lng, elLat, elLng)
                if (dist < bestDist) {
                    bestDist = dist
                    bestName = name.take(80)
                    bestCategory = cat
                    bestAddr = listOfNotNull(
                        tags.optString("addr:street", "").takeIf { it.isNotBlank() },
                        tags.optString("addr:subdistrict", "").takeIf { it.isNotBlank() }
                    ).joinToString(", ").takeIf { it.isNotBlank() }
                }
            }

            if (bestName == null) return@runCatching null
            ResolvedLocationExpense(
                latitude = lat,
                longitude = lng,
                placeName = bestName,
                addressLine = bestAddr,
                inferredCategory = bestCategory,
                confidenceDistanceMeters = bestDist.roundToInt(),
                source = "overpass"
            )
        }.getOrNull()
    }

    private fun queryNominatimReverse(lat: Double, lng: Double): ResolvedLocationExpense? {
        return runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse" +
                "?format=jsonv2&lat=$lat&lon=$lng&zoom=18&addressdetails=1&accept-language=vi"
            val body = httpGet(url) ?: return@runCatching null
            val json = JSONObject(body)
            val name = json.optString("name", "").trim().takeIf { it.isNotBlank() }
            val category = json.optString("category", "").trim()
            val type = json.optString("type", "").trim()
            val addrObj = json.optJSONObject("address")

            val houseNumber = addrObj?.optString("house_number", "").orEmpty().trim()
            val road = listOf("road", "pedestrian", "footway", "residential")
                .firstNotNullOfOrNull { k -> addrObj?.optString(k, "")?.trim()?.takeIf { it.isNotBlank() } }
                .orEmpty()
            val streetPart = when {
                houseNumber.isNotBlank() && road.isNotBlank() -> "$houseNumber $road"
                road.isNotBlank() -> road
                else -> ""
            }
            val suburb = listOf("quarter", "suburb", "neighbourhood", "village", "hamlet")
                .firstNotNullOfOrNull { k -> addrObj?.optString(k, "")?.trim()?.takeIf { it.isNotBlank() } }
            val district = listOf("city_district", "county", "town", "city")
                .firstNotNullOfOrNull { k -> addrObj?.optString(k, "")?.trim()?.takeIf { it.isNotBlank() } }

            val shortAddress = listOfNotNull(
                streetPart.takeIf { it.isNotBlank() },
                suburb ?: district
            ).distinct().joinToString(", ").takeIf { it.isNotBlank() }

            val fullAddress = listOfNotNull(
                streetPart.takeIf { it.isNotBlank() },
                suburb,
                district
            ).distinct().joinToString(", ").takeIf { it.isNotBlank() }

            val inferred = when (category.lowercase(Locale.ROOT)) {
                "amenity" -> mapOsmTagsToCategory(amenity = type, name = name.orEmpty())
                "shop" -> mapOsmTagsToCategory(shop = type, name = name.orEmpty())
                "leisure" -> mapOsmTagsToCategory(leisure = type, name = name.orEmpty())
                "healthcare" -> mapOsmTagsToCategory(healthcare = type, name = name.orEmpty())
                else -> null
            } ?: name?.let { inferCategoryFromText(it) }

            val cleanVenue = name?.takeIf {
                !it.equals(road, ignoreCase = true) && !it.all { ch -> ch.isDigit() || ch == '+' || ch == '-' }
            }

            ResolvedLocationExpense(
                latitude = lat,
                longitude = lng,
                placeName = cleanVenue?.take(80),
                addressLine = shortAddress?.take(90),
                inferredCategory = inferred,
                confidenceDistanceMeters = if (inferred != null) 45 else null,
                source = "nominatim",
                fullAddress = fullAddress?.take(120)
            )
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun resolveWithAndroidGeocoder(context: Context, lat: Double, lng: Double): Pair<String?, String?> {
        return runCatching {
            if (!Geocoder.isPresent()) return@runCatching null to null
            val geocoder = Geocoder(context, Locale("vi", "VN"))
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            val addr = addresses?.firstOrNull() ?: return@runCatching null to null
            val house = addr.subThoroughfare?.trim().orEmpty()
            val street = addr.thoroughfare?.trim().orEmpty()
            val streetPart = when {
                house.isNotBlank() && street.isNotBlank() -> "$house $street"
                street.isNotBlank() -> street
                else -> addr.featureName?.takeIf { it.length > 2 && !it.all { c -> c.isDigit() || c == '+' } }
            }
            val shortAddr = listOfNotNull(
                streetPart,
                addr.subLocality ?: addr.subAdminArea
            ).distinct().take(2).joinToString(", ").takeIf { it.isNotBlank() }
            val fullAddr = listOfNotNull(
                streetPart,
                addr.subLocality,
                addr.subAdminArea,
                addr.adminArea
            ).distinct().take(3).joinToString(", ").takeIf { it.isNotBlank() }
            shortAddr to fullAddr
        }.getOrDefault(null to null)
    }

    fun mapOsmTagsToCategory(
        amenity: String = "",
        shop: String = "",
        leisure: String = "",
        healthcare: String = "",
        cuisine: String = "",
        name: String = ""
    ): TransactionCategory? {
        val a = amenity.lowercase(Locale.ROOT)
        val s = shop.lowercase(Locale.ROOT)
        val l = leisure.lowercase(Locale.ROOT)
        val h = healthcare.lowercase(Locale.ROOT)

        when (a) {
            "fuel", "charging_station", "parking", "car_wash", "car_rental",
            "motorcycle_parking", "taxi", "bus_station", "ferry_terminal" ->
                return TransactionCategory.TRANSPORT

            "cafe", "bubble_tea", "juice_bar", "bar", "pub", "biergarten" ->
                return TransactionCategory.DRINK

            "restaurant", "fast_food", "food_court", "street_food", "ice_cream" ->
                return TransactionCategory.FOOD

            "pharmacy", "hospital", "clinic", "dentist", "doctors" ->
                return TransactionCategory.HEALTH

            "cinema", "karaoke_box", "theatre", "nightclub", "casino", "arts_centre" ->
                return TransactionCategory.ENTERTAINMENT

            "veterinary" -> return TransactionCategory.OTHER
        }

        if (s.isNotBlank()) {
            return when (s) {
                "coffee", "tea", "beverages", "juice" -> TransactionCategory.DRINK
                "bakery", "butcher", "greengrocer", "deli", "seafood",
                "confectionery", "pastry", "cheese", "chocolate", "food" -> TransactionCategory.FOOD
                "chemist", "medical_supply", "optician", "herbalist", "nutrition_supplements" -> TransactionCategory.HEALTH
                "car_repair", "motorcycle_repair", "tyres", "car_parts", "bicycle", "motorcycle" -> TransactionCategory.TRANSPORT
                "supermarket", "convenience", "department_store", "mall", "general",
                "clothes", "shoes", "bag", "jewelry", "beauty", "cosmetics", "hairdresser",
                "electronics", "mobile_phone", "computer", "hifi", "appliance", "furniture",
                "hardware", "stationery", "books", "gift", "toys", "sports", "baby_goods",
                "variety_store", "kiosk", "alcohol" -> TransactionCategory.SHOPPING
                else -> inferCategoryFromText(name) ?: TransactionCategory.SHOPPING
            }
        }

        if (h.isNotBlank()) return TransactionCategory.HEALTH

        if (l.isNotBlank()) {
            return when (l) {
                "fitness_centre", "sports_centre", "swimming_pool", "stadium" -> TransactionCategory.HEALTH
                "amusement_arcade", "bowling_alley", "escape_game", "water_park", "theme_park" -> TransactionCategory.ENTERTAINMENT
                else -> null
            }
        }

        if (cuisine.isNotBlank()) return TransactionCategory.FOOD

        return inferCategoryFromText(name)
    }

    /**
     * Infers a Vietnamese expense category from a venue or short description name.
     */
    fun inferCategoryFromText(raw: String): TransactionCategory? {
        val f = foldVi(raw)
        if (f.isBlank()) return null

        return when {
            containsPhrase(
                f,
                "do xang", "cay xang", "xang dau", "petrolimex", "pvoil", "shell",
                "gui xe", "giu xe", "bai xe", "rua xe", "sua xe", "thay nhot", "grab", "xanh sm", "taxi"
            ) -> TransactionCategory.TRANSPORT

            containsPhrase(
                f,
                "ca phe", "coffee", "cafe", "tra sua", "milk tea", "highlands", "phuc long",
                "katinat", "starbucks", "mixue", "tocotoco", "ding tea", "gong cha", "koi the",
                "phe la", "tra chanh", "tra dao", "sinh to", "nuoc ep", "bia", "pub"
            ) -> TransactionCategory.DRINK

            containsPhrase(
                f,
                "bun", "pho", "com", "chao", "mi ", "hu tieu", "banh mi", "banh trang",
                "nem", "nuong", "lau", "quan an", "nha hang", "an sang", "an trua", "an toi",
                "an vat", "an dem", "xien", "oc ", "hai san", "ga ran", "kfc", "lotteria",
                "jollibee", "pizza", "sushi", "tiem banh", "bakery", "kem", "che ", "bep"
            ) -> TransactionCategory.FOOD

            containsPhrase(
                f,
                "nha thuoc", "long chau", "pharmacity", "an khang", "benh vien", "phong kham",
                "nha khoa", "y te", "thuoc", "gym", "fitness", "yoga"
            ) -> TransactionCategory.HEALTH

            containsPhrase(
                f,
                "cgv", "lotte cinema", "galaxy", "bhd", "rap phim", "karaoke", "bida",
                "net", "cyber", "game", "netflix", "spotify"
            ) -> TransactionCategory.ENTERTAINMENT

            containsPhrase(
                f,
                "dien luc", "evn", "tien dien", "tien nuoc", "internet", "fpt", "vnpt",
                "viettel", "chung cu", "tien nha", "thue nha", "phong tro"
            ) -> TransactionCategory.HOUSING

            containsPhrase(
                f,
                "winmart", "vinmart", "bach hoa xanh", "coopmart", "circle k", "gs25",
                "familymart", "7-eleven", "sieu thi", "tap hoa", "cho ", "dien may",
                "cellphones", "the gioi di dong", "fpt shop", "shopee", "lazada", "tiki",
                "loa", "tai nghe", "chuot", "ban phim", "sac", "cap", "op lung",
                "quan ao", "giay", "my pham", "shop", "store", "mart", "market", "mall"
            ) -> TransactionCategory.SHOPPING

            else -> null
        }
    }

    private fun containsPhrase(folded: String, vararg phrases: String): Boolean {
        val padded = " $folded "
        return phrases.any { p ->
            val clean = p.trim()
            if (clean.length <= 3) {
                padded.contains(" $clean ") || padded.contains(" $clean,") || padded.contains(" $clean.")
            } else {
                folded.contains(clean)
            }
        }
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return r * 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    private fun gridKey(lat: Double, lng: Double): String {
        // ~55m grid cell
        val latCell = (lat * 2000.0).roundToInt()
        val lngCell = (lng * 2000.0).roundToInt()
        return "${latCell}_$lngCell"
    }

    private fun readCache(
        context: Context,
        key: String,
        lat: Double,
        lng: Double
    ): ResolvedLocationExpense? {
        return runCatching {
            val raw = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
                .getString(key, null) ?: return@runCatching null
            val json = JSONObject(raw)
            val ts = json.optLong("ts", 0L)
            if (System.currentTimeMillis() - ts > CACHE_TTL_MS) return@runCatching null
            val catName = json.optString("cat", "").takeIf { it.isNotBlank() }
            val cat = catName?.let { runCatching { TransactionCategory.valueOf(it) }.getOrNull() }
            ResolvedLocationExpense(
                latitude = lat,
                longitude = lng,
                placeName = json.optString("place", "").takeIf { it.isNotBlank() },
                addressLine = json.optString("addr", "").takeIf { it.isNotBlank() },
                inferredCategory = cat,
                confidenceDistanceMeters = if (json.has("dist")) json.optInt("dist") else null,
                source = "cache",
                fullAddress = json.optString("fullAddr", "").takeIf { it.isNotBlank() }
            )
        }.getOrNull()
    }

    private fun writeCache(context: Context, key: String, result: ResolvedLocationExpense) {
        runCatching {
            val json = JSONObject().apply {
                put("ts", System.currentTimeMillis())
                result.placeName?.let { put("place", it) }
                result.addressLine?.let { put("addr", it) }
                result.fullAddress?.let { put("fullAddr", it) }
                result.inferredCategory?.let { put("cat", it.name) }
                result.confidenceDistanceMeters?.let { put("dist", it) }
            }
            context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(key, json.toString())
                .apply()
        }
    }

    private fun foldVi(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
    }
}
