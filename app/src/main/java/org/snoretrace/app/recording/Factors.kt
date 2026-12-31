package org.snoretrace.app.recording

import org.json.JSONArray
import org.json.JSONObject
import org.snoretrace.app.domain.*

fun encodeFactors(factors: List<Factor>) = JSONArray().apply {
    for (f in factors) put(JSONObject().put("id", f.id).put("label", f.label).put("type", f.kind.name)
        .put("options", JSONArray(f.options)).put("value", f.value).put("archived", f.archived))
}

fun decodeFactors(array: JSONArray): List<Factor> {
    require(array.length() <= 100)
    return List(array.length()) { i ->
        val f = array.getJSONObject(i)
        val options = f.getJSONArray("options")
        Factor(f.getString("id"), f.getString("label"), Kind.valueOf(f.getString("type")),
            List(options.length()) { options.getString(it) }, f.getString("value"), f.getBoolean("archived"))
    }.also { require(Entry(it).valid()) }
}
