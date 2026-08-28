package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.HealthOutboxEntity
import co.edu.unicauca.teachlog.data.mapper.HealthBatchResponseValidator
import co.edu.unicauca.teachlog.data.remote.api.HealthDataApi
import co.edu.unicauca.teachlog.data.remote.dto.HealthBatchErrorDto
import co.edu.unicauca.teachlog.data.remote.dto.HealthBatchRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationDto
import co.edu.unicauca.teachlog.domain.repository.HealthBatchSyncRepository
import co.edu.unicauca.teachlog.domain.repository.HealthBatchSyncResult
import java.io.IOException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class HealthBatchSyncRepositoryImpl(
    database: TeachLogDatabase,
    private val api: HealthDataApi,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : HealthBatchSyncRepository {
    private val dao = database.healthSyncDao()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = true }

    override suspend fun syncNextBatch(teacherId: String): HealthBatchSyncResult {
        val candidates = dao.getPendingCandidates(teacherId, MAX_OPERATIONS)
        if (candidates.isEmpty()) return HealthBatchSyncResult(0, 0, 0)

        val decoded = mutableListOf<Pair<HealthOutboxEntity, HealthOperationDto>>()
        var blocked = 0
        candidates.forEach { candidate ->
            if (candidate.payloadByteSize < 0 || candidate.payloadByteSize > MAX_PAYLOAD_BYTES) {
                dao.markBlocked(candidate.id, "PAYLOAD_TOO_LARGE", nowMillis())
                blocked++
                return@forEach
            }
            val entity = candidate.withPayload(readPayload(candidate.id, candidate.payloadCharLength))
            val operation = runCatching {
                json.decodeFromString<HealthOperationDto>(requireNotNull(entity.payloadJson))
            }.getOrNull()
            if (operation == null) {
                dao.markBlocked(entity.id, "INVALID_LOCAL_PAYLOAD", nowMillis())
                blocked++
            } else {
                decoded += entity to operation
            }
        }
        if (decoded.isEmpty()) return HealthBatchSyncResult(candidates.size, 0, blocked)

        val selected = selectWithinLimit(decoded)
        if (selected.isEmpty()) {
            val oversized = decoded.first().first
            dao.markBlocked(oversized.id, "PAYLOAD_TOO_LARGE", nowMillis())
            return HealthBatchSyncResult(1, 0, blocked + 1)
        }
        val result = send(selected)
        return result.copy(blocked = result.blocked + blocked)
    }

    private suspend fun readPayload(id: String, charLength: Int): String? {
        if (charLength < 0) return null
        val payload = StringBuilder(charLength)
        var start = 1
        while (payload.length < charLength) {
            val chunk = dao.getPayloadChunk(id, start, PAYLOAD_CHUNK_CHARS) ?: return null
            if (chunk.isEmpty()) break
            payload.append(chunk)
            start += chunk.length
        }
        return payload.toString()
    }

    private fun selectWithinLimit(
        candidates: List<Pair<HealthOutboxEntity, HealthOperationDto>>,
    ): List<Pair<HealthOutboxEntity, HealthOperationDto>> {
        val selected = mutableListOf<Pair<HealthOutboxEntity, HealthOperationDto>>()
        for (candidate in candidates) {
            val proposed = selected + candidate
            val bytes = json.encodeToString(
                HealthBatchRequestDto(proposed.map { it.second })
            ).encodeToByteArray().size
            if (bytes > MAX_PAYLOAD_BYTES) break
            selected += candidate
        }
        return selected
    }

    private suspend fun send(
        batch: List<Pair<HealthOutboxEntity, HealthOperationDto>>,
    ): HealthBatchSyncResult {
        val ids = batch.map { it.first.id }
        dao.markAttempted(ids, nowMillis())
        val response = api.sendBatch(HealthBatchRequestDto(batch.map { it.second }))
        if (response.isSuccessful) {
            val results = response.body()?.results.orEmpty()
            if (!HealthBatchResponseValidator.isValid(batch.map { it.second }, results)) {
                throw IOException("INCOHERENT_BATCH_RESPONSE")
            }
            dao.deleteConfirmed(ids)
            return HealthBatchSyncResult(batch.size, batch.size, 0)
        }

        if (response.code() == 413 && batch.size > 1) {
            val middle = batch.size / 2
            val first = send(batch.subList(0, middle))
            val second = send(batch.subList(middle, batch.size))
            return HealthBatchSyncResult(
                attempted = first.attempted + second.attempted,
                confirmed = first.confirmed + second.confirmed,
                blocked = first.blocked + second.blocked,
                authorizationDenied = first.authorizationDenied || second.authorizationDenied,
            )
        }

        val error = response.errorBody()?.string()?.let { body ->
            runCatching { json.decodeFromString<HealthBatchErrorDto>(body) }.getOrNull()
        }
        if (response.code() == 403) {
            return HealthBatchSyncResult(batch.size, 0, 0, authorizationDenied = true)
        }
        if (response.code() == 401) throw IOException("AUTHENTICATION_REQUIRED")
        if (response.code() >= 500) throw IOException(error?.code ?: "SERVER_ERROR")

        val target = error?.operationIndex?.takeIf { it in batch.indices }
        if (target != null) {
            dao.markBlocked(batch[target].first.id, error.code, nowMillis())
            return HealthBatchSyncResult(batch.size, 0, 1)
        }
        if (response.code() == 413 && batch.size == 1) {
            dao.markBlocked(batch.single().first.id, "PAYLOAD_TOO_LARGE", nowMillis())
            return HealthBatchSyncResult(1, 0, 1)
        }
        batch.forEach { dao.markBlocked(it.first.id, error?.code ?: "HTTP_${response.code()}", nowMillis()) }
        return HealthBatchSyncResult(batch.size, 0, batch.size)
    }

    private companion object {
        const val MAX_OPERATIONS = 1000
        const val MAX_PAYLOAD_BYTES = 10 * 1024 * 1024
        const val PAYLOAD_CHUNK_CHARS = 256 * 1024
    }
}
