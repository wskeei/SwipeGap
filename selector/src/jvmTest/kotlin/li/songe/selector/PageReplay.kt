package li.songe.selector

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

// Reuse the JVM selector suite's node model and attribute/method adapter.
private fun loadPage(tree: JsonObject): Node {
    var nextId = 0
    fun visit(data: JsonObject, parent: Node?, depth: Int): Node {
        val node = Node(nextId++, parent)
        for ((key, value) in data) {
            if (key != "children") node.attr[key] = value.jsonPrimitive
        }
        node.attr["depth"] = JsonPrimitive(depth)
        for (child in data.getValue("children").jsonArray) {
            node.children.add(visit(child.jsonObject, node, depth + 1))
        }
        return node
    }
    return visit(tree, null, 0)
}

private fun JsonObject.strings(key: String): List<String> {
    val value = this[key] ?: return emptyList()
    return value.jsonArray.map { it.jsonPrimitive.content }
}

/** Replay the page predicates of an app group, without executing any actions. */
fun replayPages(groupJson: String, samplesJson: String): List<List<Int>> {
    val group = Json.parseToJsonElement(groupJson).jsonObject
    val samples = Json.parseToJsonElement(samplesJson).jsonObject
    val pkg = samples.getValue("package").jsonPrimitive.content
    val types = initDefaultTypeInfo()
    // Do not report a successful replay for conditions the sanitized tree cannot model.
    val unavailable = setOf("left", "top", "right", "bottom", "width", "height", "editable")
    for (type in listOf(types.globalType, types.contextType, types.nodeType)) {
        type.props = type.props.filterNot { it.name in unavailable }
    }
    val rules = group.getValue("rules").jsonArray.map { raw ->
        val rule = raw.jsonObject
        fun activities(key: String) = (if (key in rule) rule else group).strings(key).map {
            if (it.startsWith('.')) pkg + it else it
        }
        fun parse(key: String) = rule.strings(key).map { source ->
            Selector.parse(source).also { it.checkType(types.globalType) }
        }
        val include = activities("activityIds")
        val exclude = activities("excludeActivityIds")
        val all = parse("matches")
        val any = parse("anyMatches")
        // A11yContext.queryRule rejects a hit in either exclusion list.
        val none = parse("excludeMatches") + parse("excludeAllMatches")
        require(all.isNotEmpty() || any.isNotEmpty())
        val test: (String, Node) -> Boolean = { activity, root ->
            fun hit(selector: Selector) =
                selector.match(root, transform, MatchOption.default) != null ||
                    transform.querySelector(root, selector) != null
            (include.isEmpty() || include.any { activity.startsWith(it) }) &&
                exclude.none { activity.startsWith(it) } &&
                (any.isEmpty() || any.any(::hit)) && all.all(::hit) && none.none(::hit)
        }
        test
    }
    require(rules.isNotEmpty())
    return samples.getValue("pages").jsonArray.map { sample ->
        val page = sample.jsonObject
        require(page["structureComplete"] == JsonPrimitive(true)) {
            "Cannot verify a page whose sanitized topology is incomplete or unknown"
        }
        val root = loadPage(page.getValue("tree").jsonObject)
        val activity = page.getValue("activity").jsonPrimitive.content
        rules.indices.filter { rules[it](activity, root) }.map { it + 1 }
    }
}

fun main() {
    val input = System.`in`.bufferedReader(Charsets.UTF_8)
    val group = input.readLine()
    val samples = input.readLine()
    println("PAGE_RESULTS=" + Json.encodeToString(replayPages(group, samples)))
}
