package com.ojolfund.app.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Body `POST /auth/login`. */
data class LoginRequest(val email: String, val password: String)

/** Body `POST /auth/register`. */
data class RegisterRequest(val name: String, val email: String, val password: String)

/** Data pengguna dari backend. Field nullable: login dan register tidak mengirim phone, area, dan avatar. */
data class UserDto(
    val id: String? = null,
    val name: String? = null,
    val email: String? = null,
    val role: String? = null,
    val phone: String? = null,
    @SerializedName("area_narik") val areaNarik: String? = null,
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

/** Response 200 `POST /auth/login`. */
data class LoginResponse(val message: String, val token: String, val user: UserDto)

/** Response 201 `POST /auth/register`. */
data class RegisterResponse(val message: String, val user: UserDto)

/** Response 200 `GET /auth/me`. */
data class MeResponse(val message: String, val user: UserDto)

/** Body `PUT /auth/me`. Nilai kosong mengosongkan kolom; email tidak bisa diubah. */
data class UpdateMeRequest(val name: String, val phone: String, @SerializedName("area_narik") val areaNarik: String)

/** Body `PUT /auth/password`. */
data class ChangePasswordRequest(
    @SerializedName("current_password") val currentPassword: String,
    @SerializedName("new_password") val newPassword: String
)

/** Response galat (400, 401, 409, 500): `{ "message": "..." }`. */
data class ErrorResponse(val message: String? = null)
