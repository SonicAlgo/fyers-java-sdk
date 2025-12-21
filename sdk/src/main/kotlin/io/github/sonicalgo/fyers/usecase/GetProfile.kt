package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonAlias
import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.DataResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches user profile from API. */
@JvmSynthetic
internal fun executeGetProfile(apiClient: ApiClient): ProfileData {
    val response: DataResponse<ProfileData> = apiClient.get(
        endpoint = "/profile",
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.dataOrThrow()
}

/**
 * User profile data containing basic client details.
 * Note: PII information is masked as per privacy policy.
 *
 * @property name Name of the client
 * @property displayName Display name, if any, provided by the client
 * @property fyId The client id of the fyers user
 * @property image URL link to the user's profile picture, if any
 * @property emailId Email address of the client (masked)
 * @property pan PAN of the client (masked)
 * @property pinChangeDate Date when last PIN was updated
 * @property pwdChangeDate Date when last password was updated
 * @property mobileNumber Registered mobile number (masked)
 * @property totp Status of TOTP (Time-based One-Time Password) enabled
 * @property pwdToExpire Number of days until the current password expires
 * @property ddpiEnabled Status of DDPI (Demat Debit and Pledge Instruction)
 * @property mtfEnabled Status of MTF (Margin Trading Facility)
 */
data class ProfileData(
    @JsonProperty("name")
    val name: String?,

    @JsonProperty("display_name")
    val displayName: String?,

    @JsonProperty("fy_id")
    val fyId: String?,

    @JsonProperty("image")
    val image: String?,

    @JsonProperty("email_id")
    val emailId: String?,

    @JsonProperty("PAN")
    @JsonAlias("pan")
    val pan: String?,

    @JsonProperty("pin_change_date")
    val pinChangeDate: String?,

    @JsonProperty("pwd_change_date")
    val pwdChangeDate: String?,

    @JsonProperty("mobile_number")
    val mobileNumber: String?,

    @JsonProperty("totp")
    val totp: Boolean?,

    @JsonProperty("pwd_to_expire")
    val pwdToExpire: Int?,

    @JsonProperty("ddpi_enabled")
    val ddpiEnabled: Boolean?,

    @JsonProperty("mtf_enabled")
    val mtfEnabled: Boolean?
)
