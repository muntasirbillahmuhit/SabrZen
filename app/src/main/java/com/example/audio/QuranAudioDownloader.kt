package com.example.audio

import android.content.Context
import com.example.data.NetworkClient
import com.example.data.Reciter
import com.example.data.Surah
import com.example.data.SurahDownloadState
import com.example.data.SurahDownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class QuranAudioDownloader(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext ?: context
    private val httpClient by lazy {
        NetworkClient.okHttpClient.newBuilder()
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val activeJobs = ConcurrentHashMap<String, Job>()
    @Volatile
    private var activeReciterId: String? = null
    @Volatile
    private var refreshJob: Job? = null

    private val _downloadStates = MutableStateFlow<Map<Int, SurahDownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<Int, SurahDownloadState>> = _downloadStates.asStateFlow()

    fun localAyahFile(reciterId: String, surahNumber: Int, ayahInSurah: Int): File =
        Companion.localAyahFile(appContext, reciterId, surahNumber, ayahInSurah)

    fun isAyahDownloaded(reciterId: String, surahNumber: Int, ayahInSurah: Int): Boolean {
        val file = localAyahFile(reciterId, surahNumber, ayahInSurah)
        return file.exists() && file.length() > MIN_AUDIO_BYTES
    }

    fun refreshStatesForReciter(reciterId: String, surahs: List<Surah>) {
        activeReciterId = reciterId
        refreshJob?.cancel()
        refreshJob = scope.launch(Dispatchers.IO) {
            val next = HashMap<Int, SurahDownloadState>(surahs.size)
            val existing = _downloadStates.value
            val reciterRoot = File(appContext.filesDir, "quran_audio/$reciterId")
            val hasReciterRoot = reciterRoot.exists() && reciterRoot.isDirectory
            for (surah in surahs) {
                ensureActive()
                val activeJob = activeJobs[jobKey(reciterId, surah.number)]
                val existingState = existing[surah.number]?.takeIf { it.reciterId == reciterId }
                if (activeJob != null && activeJob.isActive && existingState != null) {
                    next[surah.number] = existingState
                    continue
                }
                val count = if (hasReciterRoot) {
                    val dir = File(reciterRoot, surah.number.toString())
                    val files = dir.listFiles()
                    if (files != null && files.isNotEmpty()) {
                        val validNames = HashSet<String>(files.size)
                        for (file in files) {
                            if (file.length() > MIN_AUDIO_BYTES) {
                                validNames.add(file.name)
                            }
                        }
                        surah.ayahs.count { "${it.numberInSurah}.mp3" in validNames }
                    } else 0
                } else 0
                val status = when {
                    surah.ayahs.isNotEmpty() && count == surah.ayahs.size -> SurahDownloadStatus.DOWNLOADED
                    activeJob != null && activeJob.isActive -> SurahDownloadStatus.DOWNLOADING
                    else -> SurahDownloadStatus.NOT_DOWNLOADED
                }
                next[surah.number] = SurahDownloadState(
                    surahNumber = surah.number,
                    reciterId = reciterId,
                    status = status,
                    downloadedAyahs = count,
                    totalAyahs = surah.numberOfAyahs
                )
            }
            if (activeReciterId == reciterId) {
                _downloadStates.value = next
            }
        }
    }

    fun downloadSurah(reciter: Reciter, surah: Surah) {
        if (surah.ayahs.isEmpty()) return
        val key = jobKey(reciter.id, surah.number)
        if (activeJobs[key]?.isActive == true) return

        val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            val currentJob = coroutineContext[Job]
            val dir = File(appContext.filesDir, "quran_audio/${reciter.id}/${surah.number}")
            if (!dir.exists()) dir.mkdirs()

            val total = surah.ayahs.size
            var completed = surah.ayahs.count { isAyahDownloaded(reciter.id, surah.number, it.numberInSurah) }
            updateState(
                SurahDownloadState(
                    surahNumber = surah.number,
                    reciterId = reciter.id,
                    status = SurahDownloadStatus.DOWNLOADING,
                    downloadedAyahs = completed,
                    totalAyahs = total
                )
            )
            try {
                for (ayah in surah.ayahs) {
                    ensureActive()
                    val target = localAyahFile(reciter.id, surah.number, ayah.numberInSurah)
                    if (target.exists() && target.length() > MIN_AUDIO_BYTES) continue

                    val url = reciter.audioUrl(surah.number, ayah.numberInSurah, ayah.number)
                    val request = Request.Builder().url(url).build()
                    val tmpFile = File(dir, "${ayah.numberInSurah}.mp3.tmp")
                    val call = httpClient.newCall(request)
                    val cancelHandle = currentJob?.invokeOnCompletion { cause ->
                        if (cause != null) call.cancel()
                    }
                    try {
                        call.execute().use { response ->
                            if (!response.isSuccessful) {
                                throw IllegalStateException("HTTP ${response.code()}")
                            }
                            val body = response.body() ?: throw IllegalStateException("Empty audio body")
                            tmpFile.outputStream().use { out ->
                                body.byteStream().copyTo(out)
                            }
                        }
                        if (!tmpFile.renameTo(target)) {
                            tmpFile.copyTo(target, overwrite = true)
                            tmpFile.delete()
                        }
                    } catch (e: Exception) {
                        tmpFile.delete()
                        throw e
                    } finally {
                        cancelHandle?.dispose()
                    }
                    completed++
                    updateState(
                        SurahDownloadState(
                            surahNumber = surah.number,
                            reciterId = reciter.id,
                            status = SurahDownloadStatus.DOWNLOADING,
                            downloadedAyahs = completed,
                            totalAyahs = total
                        )
                    )
                }
                updateState(
                    SurahDownloadState(
                        surahNumber = surah.number,
                        reciterId = reciter.id,
                        status = SurahDownloadStatus.DOWNLOADED,
                        downloadedAyahs = total,
                        totalAyahs = total
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                updateState(
                    SurahDownloadState(
                        surahNumber = surah.number,
                        reciterId = reciter.id,
                        status = SurahDownloadStatus.ERROR,
                        downloadedAyahs = completed,
                        totalAyahs = total
                    )
                )
            } finally {
                if (currentJob != null) {
                    activeJobs.remove(key, currentJob)
                } else {
                    activeJobs.remove(key)
                }
            }
        }
        val existing = activeJobs.putIfAbsent(key, job)
        if (existing != null && existing.isActive) {
            job.cancel()
            return
        }
        if (existing != null) {
            activeJobs[key] = job
        }
        job.start()
    }

    fun cancelDownload(reciterId: String, surahNumber: Int, totalAyahs: Int) {
        val key = jobKey(reciterId, surahNumber)
        activeJobs.remove(key)?.cancel()
        updateState(
            SurahDownloadState(
                surahNumber = surahNumber,
                reciterId = reciterId,
                status = SurahDownloadStatus.NOT_DOWNLOADED,
                downloadedAyahs = 0,
                totalAyahs = totalAyahs
            )
        )
    }

    fun deleteDownloadedSurah(reciterId: String, surahNumber: Int, totalAyahs: Int) {
        cancelDownload(reciterId, surahNumber, totalAyahs)
        scope.launch(Dispatchers.IO) {
            val dir = File(appContext.filesDir, "quran_audio/$reciterId/$surahNumber")
            if (dir.exists()) {
                dir.deleteRecursively()
            }
            updateState(
                SurahDownloadState(
                    surahNumber = surahNumber,
                    reciterId = reciterId,
                    status = SurahDownloadStatus.NOT_DOWNLOADED,
                    downloadedAyahs = 0,
                    totalAyahs = totalAyahs
                )
            )
        }
    }

    private fun updateState(state: SurahDownloadState) {
        val selected = activeReciterId
        if (selected != null && selected != state.reciterId) return
        _downloadStates.update { current ->
            current + (state.surahNumber to state)
        }
    }

    private fun jobKey(reciterId: String, surahNumber: Int): String = "$reciterId:$surahNumber"

    companion object {
        internal const val MIN_AUDIO_BYTES = 128L

        internal fun localAyahFile(
            context: Context,
            reciterId: String,
            surahNumber: Int,
            ayahInSurah: Int
        ): File {
            val base = (context.applicationContext ?: context).filesDir
            val dir = File(base, "quran_audio/$reciterId/$surahNumber")
            return File(dir, "$ayahInSurah.mp3")
        }
    }
}
