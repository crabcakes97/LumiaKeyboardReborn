package com.cronch.wpkeyboard

/** Claim and publish dictionary work atomically; a failed load can be retried. */
class DictionaryLoadRegistry<K, V : Any> {
    private val values = HashMap<K, V>()
    private val loading = HashSet<K>()

    @Synchronized fun claim(key: K): Boolean =
        !values.containsKey(key) && loading.add(key)

    @Synchronized fun complete(key: K, value: V) {
        check(loading.remove(key)) { "Dictionary load was not claimed" }
        values[key] = value
    }

    @Synchronized fun fail(key: K) { loading.remove(key) }
    @Synchronized fun get(key: K): V? = values[key]
}
