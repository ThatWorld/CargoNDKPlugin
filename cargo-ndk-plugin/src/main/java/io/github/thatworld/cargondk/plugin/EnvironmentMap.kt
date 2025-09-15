package io.github.thatworld.cargondk.plugin

class EnvironmentMap : LinkedHashMap<String, List<String>> {
    constructor() : super()

    constructor(initialCapacity: Int) : super(initialCapacity)

    constructor(initialCapacity: Int, loadFactor: Float) : super(initialCapacity, loadFactor)

    constructor(original: Map<out String, List<String>>) : super(original)

    override fun get(key: String): List<String> = super.get(key) ?: emptyList()

    override fun put(key: String, value: List<String>): List<String> = super.put(key, value) ?: emptyList()

    fun joinValues(separator: String = " "): Map<String, String> {
        return mapValues { entry ->
            entry.value.joinToString(separator)
        }
    }
}