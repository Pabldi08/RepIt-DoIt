package com.pad.repitdoit.core.remotedatabase

internal class SupabaseConfig private constructor(
    val projectUrl: String,
    val publishableKey: String
) {
    companion object {
        private const val PROJECT_URL = "https://zhefcntflpkxuqldiebf.supabase.co"
        private const val PUBLISHABLE_KEY = "sb_publishable_QHxv-NvSdIP2yf0OruAAAw_MBq4twUQ"
        private const val PUBLISHABLE_KEY_PREFIX = "sb_publishable_"

        fun loadOrNull(): SupabaseConfig? {
            val projectUrl = PROJECT_URL.trim()
            val publishableKey = PUBLISHABLE_KEY.trim()

            if (!projectUrl.startsWith("https://") || projectUrl.length == "https://".length) {
                return null
            }
            if (!publishableKey.startsWith(PUBLISHABLE_KEY_PREFIX) ||
                publishableKey.length == PUBLISHABLE_KEY_PREFIX.length
            ) {
                return null
            }

            return SupabaseConfig(projectUrl, publishableKey)
        }
    }
}
