package com.example.comnhalacanh.data.auth

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

interface AuthApi {
    @POST("v1/auth/register") suspend fun register(@Body request: RegisterRequest): Response<RegistrationDto>
    @POST("v1/auth/verify-email") suspend fun verifyEmail(@Body request: VerifyEmailRequest): Response<VerificationDto>
    @POST("v1/auth/resend-verification") suspend fun resendVerification(@Body request: ResendVerificationRequest): Response<ResendVerificationDto>
    @POST("v1/auth/login") suspend fun login(@Body request: LoginRequest): Response<LoginDto>
    @POST("v1/auth/refresh") suspend fun refresh(@Body request: RefreshRequest): Response<TokenDto>
    @POST("v1/auth/logout") suspend fun logout(@Body request: RefreshRequest): Response<Unit>
    @GET("v1/me") suspend fun me(@Header("Authorization") authorization: String): Response<AuthUserDto>
}
