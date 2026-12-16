package com.s0ph13.drm.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** HTTP Basic credentials for one HTTPS origin. The password is encrypted before storage. */
@Entity(tableName = "site_credentials")
data class SiteCredential(
    @PrimaryKey val origin: String,
    val username: String,
    val password: String
)

fun SiteCredential.encrypted(cipher: SecretCipher): SiteCredential =
    copy(password = cipher.encrypt(password))

fun SiteCredential.decrypted(cipher: SecretCipher): SiteCredential {
    val plain = if (cipher.isEncrypted(password)) cipher.decrypt(password).orEmpty() else password
    return copy(password = plain)
}
