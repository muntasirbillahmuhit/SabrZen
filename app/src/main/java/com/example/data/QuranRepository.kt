package com.example.data

import android.content.Context
import com.google.gson.stream.JsonReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.http.GET
import retrofit2.http.Path
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

private interface AlQuranCloudApi {
    @GET("v1/surah/{number}/en.transliteration")
    suspend fun getSurahTransliteration(@Path("number") surahNumber: Int): AlQuranSurahResponse
}

private data class AlQuranSurahResponse(
    val code: Int = 0,
    val data: AlQuranSurahData? = null
)

private data class AlQuranSurahData(
    val number: Int = 0,
    val ayahs: List<AlQuranAyahDto> = emptyList()
)

private data class AlQuranAyahDto(
    val numberInSurah: Int = 0,
    val text: String = ""
)

class QuranRepository(context: Context) {
    private val appContext = context.applicationContext ?: context
    private val translitCache = ConcurrentHashMap<Int, Map<Int, String>>()

    companion object {
        private const val ASSET_BUFFER_BYTES = 32 * 1024

        @Volatile
        private var cachedFullSurahs: List<Surah>? = null
        private val cacheLock = Any()
    }

    private val api: AlQuranCloudApi by lazy {
        NetworkClient.createRetrofit("https://api.alquran.cloud/")
            .create(AlQuranCloudApi::class.java)
    }

    fun loadAllSurahsSync(): List<Surah> {
        cachedFullSurahs?.let { return it }
        synchronized(cacheLock) {
            cachedFullSurahs?.let { return it }
            val sampleBySurah = IslamicData.sampleSurahs.associateBy { it.number }
            val loaded = runCatching {
                appContext.assets.open("quran_full.json").use { raw ->
                    BufferedReader(InputStreamReader(raw, Charsets.UTF_8), ASSET_BUFFER_BYTES).use { buffered ->
                        JsonReader(buffered).use { reader ->
                            parseFullQuran(reader, sampleBySurah)
                        }
                    }
                }
            }.getOrNull()

            if (!loaded.isNullOrEmpty()) {
                cachedFullSurahs = loaded
                return loaded
            }
            return IslamicData.sampleSurahs
        }
    }

    private fun parseFullQuran(
        reader: JsonReader,
        sampleBySurah: Map<Int, Surah>
    ): List<Surah> {
        val surahs = ArrayList<Surah>(114)
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "surahs" -> {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        surahs.add(parseSurah(reader, sampleBySurah))
                    }
                    reader.endArray()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return surahs
    }

    private fun parseSurah(
        reader: JsonReader,
        sampleBySurah: Map<Int, Surah>
    ): Surah {
        var number = 0
        var arabicName = ""
        var englishName = ""
        var englishTranslation = ""
        var revelationType = ""
        var ayahCount = 0
        val ayahs = ArrayList<Ayah>()
        var curatedByAyah: Map<Int, Ayah>? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "n" -> {
                    number = reader.nextInt()
                    curatedByAyah = sampleBySurah[number]?.ayahs?.associateBy { it.numberInSurah }
                }
                "ar" -> arabicName = reader.nextString()
                "en" -> englishName = reader.nextString()
                "tr" -> englishTranslation = reader.nextString()
                "rev" -> revelationType = reader.nextString()
                "cnt" -> {
                    ayahCount = reader.nextInt()
                    if (ayahCount > 0) ayahs.ensureCapacity(ayahCount)
                }
                "ayahs" -> {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        ayahs.add(parseAyah(reader, curatedByAyah))
                    }
                    reader.endArray()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        // If "n" appeared after "ayahs" in JSON order, backfill curated metadata cleanly.
        if (number > 0 && curatedByAyah == null) {
            val fallbackCurated = sampleBySurah[number]?.ayahs?.associateBy { it.numberInSurah }
            if (!fallbackCurated.isNullOrEmpty()) {
                for (idx in ayahs.indices) {
                    val a = ayahs[idx]
                    val curated = fallbackCurated[a.numberInSurah] ?: continue
                    ayahs[idx] = a.copy(
                        transliteration = curated.transliteration,
                        tafsir = curated.tafsir
                    )
                }
            }
        }

        return Surah(
            number = number,
            name = arabicName,
            englishName = englishName,
            englishNameTranslation = englishTranslation,
            numberOfAyahs = ayahCount,
            revelationType = revelationType,
            ayahs = ayahs
        )
    }

    private fun parseAyah(
        reader: JsonReader,
        curatedByAyah: Map<Int, Ayah>?
    ): Ayah {
        var globalNum = 0
        var numberInSurah = 0
        var juz = 0
        var arabicText = ""
        var bengaliText = ""
        var englishText = ""

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "g" -> globalNum = reader.nextInt()
                "i" -> numberInSurah = reader.nextInt()
                "j" -> juz = reader.nextInt()
                "a" -> arabicText = reader.nextString()
                "bn" -> bengaliText = reader.nextString()
                "en" -> englishText = reader.nextString()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        val curated = curatedByAyah?.get(numberInSurah)
        return Ayah(
            number = globalNum,
            text = arabicText,
            numberInSurah = numberInSurah,
            juz = juz,
            translation = englishText,
            transliteration = curated?.transliteration,
            tafsir = curated?.tafsir,
            bengaliTranslation = bengaliText
        )
    }

    suspend fun loadAllSurahs(): List<Surah> {
        cachedFullSurahs?.let { return it }
        return withContext(Dispatchers.IO) {
            loadAllSurahsSync()
        }
    }

    suspend fun fetchTransliterationForSurah(surahNumber: Int): Map<Int, String> {
        translitCache[surahNumber]?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val resp = api.getSurahTransliteration(surahNumber)
                if (resp.code != 200) return@withContext emptyMap()
                val map = resp.data?.ayahs?.associate { it.numberInSurah to it.text }.orEmpty()
                if (map.isNotEmpty()) {
                    translitCache[surahNumber] = map
                }
                map
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }
}
