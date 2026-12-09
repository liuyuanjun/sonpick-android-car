package com.liuyuanjun.sonpick.model

import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.util.CarStrings

/**
 * Persistent WebDAV Server Configuration data model.
 * Stores connection credentials and automotive network parameters.
 */
data class WebDavConfig(
  val id: String,
  val name: String,
  val url: String,
  val username: String,
  val password: String,
  val isAutoConnect: Boolean = true,
  val prefetchBufferSeconds: Int = 15,
  val lastTestedLatencyMs: Int = -1,
  val lastTestedStatus: String = CarStrings.get(R.string.webdav_not_tested, "Not Tested"),
  val lastTestedSuccess: Boolean = false,
  val lastConnectedTime: Long = 0L,
  val isDefault: Boolean = false
) {
  /**
   * Returns a display-safe masked password (e.g., "••••••").
   */
  fun maskedPassword(): String {
    return if (password.isEmpty()) {
      CarStrings.get(R.string.webdav_no_password_public, "No Password (Public)")
    } else {
      "•".repeat(password.length.coerceIn(4, 12))
    }
  }
}

/**
 * Result of OkHttp WebDAV connectivity probe.
 */
data class WebDavConnectivityResult(
  val isSuccess: Boolean,
  val httpStatusCode: Int,
  val latencyMs: Long,
  val title: String,
  val detailMessage: String,
  val serverHeader: String? = null,
  val davComplianceHeader: String? = null,
  val responseBodyExcerpt: String? = null
)
