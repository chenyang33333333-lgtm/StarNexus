package zed.rainxch.core.data.repository

import eu.anifantakis.lib.ksafe.KSafe
import zed.rainxch.core.data.secure.safeDelete
import zed.rainxch.core.data.secure.safeGet
import zed.rainxch.core.data.secure.safePut

// Read and write never throw: a locked keyring degrades to defaults instead of breaking the caller.
interface SecureKeyValueStore {
    suspend fun readString(
        key: String,
        defaultValue: String = "",
    ): String

    suspend fun writeString(
        key: String,
        value: String,
    ): Boolean

    suspend fun remove(key: String): Boolean
}

class KSafeKeyValueStore(
    private val ksafe: KSafe,
) : SecureKeyValueStore {
    override suspend fun readString(
        key: String,
        defaultValue: String,
    ): String = ksafe.safeGet(key, defaultValue)

    override suspend fun writeString(
        key: String,
        value: String,
    ): Boolean = ksafe.safePut(key, value)

    override suspend fun remove(key: String): Boolean = ksafe.safeDelete(key)
}
