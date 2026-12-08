package com.example.lastbite.data.repository

import com.example.lastbite.data.model.Reservation
import com.example.lastbite.data.model.ReservationCreateRequest
import com.example.lastbite.data.remote.RetrofitClient
import kotlinx.coroutines.CancellationException
import com.google.gson.JsonParser

class ReservationRepository {
    suspend fun completePickupQr(id: Long, token: String): Result<Unit> {
        val payload = com.google.gson.JsonObject().apply { addProperty("qrToken", token) }
        val verified = request { RetrofitClient.apiService.verifyPickupQr(payload) }
        if (verified.isFailure) return Result.failure(verified.exceptionOrNull()!!)
        val matches = runCatching { verified.getOrThrow().get("reservationId").asLong == id }.getOrDefault(false)
        if (!matches) return Result.failure(ReservationRequestException("선택한 예약의 QR 코드인지 확인해 주세요.", false))
        return request { RetrofitClient.apiService.completePickupQr(id, payload) }.fold(
            onSuccess = { body ->
                val completed = runCatching {
                    body.get("reservationId").asLong == id &&
                            body.get("reservationStatus").asString == "COMPLETED" &&
                            body.get("pickupStatus").asString == "COMPLETED"
                }.getOrDefault(false)
                if (completed) Result.success(Unit)
                else Result.failure(ReservationRequestException("픽업 결과를 확인하지 못했습니다.", true))
            },
            onFailure = { Result.failure(it) }
        )
    }

    suspend fun issuePickupQr(id: Long) = request { RetrofitClient.apiService.issuePickupQr(id) }

    suspend fun completePickupManually(id: Long): Result<Unit> {
        return request { RetrofitClient.apiService.completePickupManually(id) }.fold(
            onSuccess = { body ->
                val confirmed = runCatching {
                    body.get("reservationId").asLong == id &&
                            body.get("reservationStatus").asString == "COMPLETED" &&
                            body.get("pickupStatus").asString == "COMPLETED"
                }.getOrDefault(false)
                if (confirmed) Result.success(Unit)
                else Result.failure(ReservationRequestException("픽업 결과를 확인하지 못했습니다.", true))
            },
            onFailure = { Result.failure(it) }
        )
    }

    suspend fun getSellerReservations(status: String? = null) = request { RetrofitClient.apiService.getSellerReservations(status) }
    suspend fun getSellerReservation(id: Long) = request { RetrofitClient.apiService.getSellerReservation(id) }
    suspend fun getSellerStores() = request { RetrofitClient.apiService.getMyStores() }

    suspend fun getMyReservations(status: String? = null) = request { RetrofitClient.apiService.getMyReservations(status) }
    suspend fun getMyReservation(id: Long) = request { RetrofitClient.apiService.getMyReservation(id) }
    suspend fun cancelReservation(id: Long) = request { RetrofitClient.apiService.cancelReservation(id) }

    private suspend fun <T> request(call: suspend () -> retrofit2.Response<T>): Result<T> {
        return try {
            val response = call()
            val body = response.body()
            if (response.isSuccessful && body != null) Result.success(body)
            else {
                val message = runCatching { JsonParser.parseString(response.errorBody()?.string().orEmpty()).asJsonObject.get("message")?.asString }.getOrNull()
                Result.failure(ReservationRequestException(message ?: "요청 실패 (${response.code()})", response.code() >= 500 || response.isSuccessful))
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(ReservationRequestException("서버 응답을 확인하지 못했습니다.", true)) }
    }

    suspend fun createReservation(productId: Long, quantity: Int): Result<Reservation> {
        return try {
            val response = RetrofitClient.apiService.createReservation(ReservationCreateRequest(productId, quantity))
            val body = response.body()
            if (response.code() == 201 && body != null && body.reservationId > 0 && body.status == "CONFIRMED") {
                Result.success(body)
            } else {
                val message = runCatching { JsonParser.parseString(response.errorBody()?.string().orEmpty()).asJsonObject.get("message")?.asString }.getOrNull()
                val definite = response.code() in listOf(400, 401, 403, 404, 409, 422, 429)
                Result.failure(ReservationRequestException(message ?: "예약 요청 실패 (${response.code()})", !definite))
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(ReservationRequestException("예약 결과를 확인하지 못했습니다.", true)) }
    }
}
class ReservationRequestException(message: String, val uncertain: Boolean) : Exception(message)
