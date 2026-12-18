package de.egril.defender.iam

/**
 * Reads the Keycloak base URL from the JVM environment.
 * Resolution order:
 * 1. `iam.base.url` Java system property  (e.g. -Diam.base.url=https://…)
 * 2. `IAM_BASE_URL` environment variable
 * 3. `https://sso.julianegner.de` (production default)
 */
internal fun readIamBaseUrlFromJvmEnv(): String =
    System.getProperty("iam.base.url")
        ?: System.getenv("IAM_BASE_URL")
        ?: "https://sso.julianegner.de"

/** Extracts a simple string field from a flat JSON object without a full parser. */
internal fun extractJsonStringValue(
    json: String,
    key: String,
): String? = Regex("\"${Regex.escape(key)}\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.get(1)

/** Extracts a numeric field from a flat JSON object without a full parser. */
internal fun extractJsonLongValue(
    json: String,
    key: String,
): Long? =
    Regex("\"${Regex.escape(key)}\"\\s*:\\s*(\\d+)")
        .find(json)
        ?.groupValues
        ?.get(1)
        ?.toLongOrNull()
