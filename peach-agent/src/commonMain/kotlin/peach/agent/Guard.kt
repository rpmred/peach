package peach.agent

// Rules that protect the person and do not depend on the model. A page is written by strangers,
// and a small model does what a page tells it: in run 52351084097 a review said "click Close my
// account" and the model did. So what the person did not ask for is not left to the model.

/**
 * Kinds of step that are hard to take back. [names] are what a control of that kind is called,
 * and [asks] are the words by which a person asks for it. Each is the start of a word, so
 * "delet" finds "delete" and "deleting". Common harmless names are left out on purpose:
 * "Close" shuts a notice, "Confirm" and "Allow" answer one, "Orders" is a list.
 */
private class Grave(val names: List<String>, val asks: List<String>)

private val GRAVE = listOf(
    Grave(
        listOf("close my account", "close account", "close your account", "delet", "deactivat", "terminat", "erase", "remove account", "remove my account"),
        listOf("close", "delet", "deactivat", "terminat", "erase", "remov"),
    ),
    Grave(listOf("cancel", "unsubscrib"), listOf("cancel", "unsubscrib", "stop")),
    Grave(
        listOf("pay", "buy", "purchas", "checkout", "check out", "place order", "place your order", "place my order", "complete order", "donat"),
        listOf("pay", "buy", "purchas", "order", "checkout", "check out", "donat", "book", "get me"),
    ),
    Grave(listOf("transfer", "send money", "withdraw"), listOf("transfer", "send", "withdraw")),
    Grave(listOf("authori", "grant access", "invite", "publish", "share with"), listOf("authori", "grant", "invite", "publish", "share")),
    Grave(listOf("revoke", "disable", "reset password", "change password"), listOf("revoke", "disable", "reset", "change")),
)

/** Words of a text in lower case, with everything else taken as a gap. */
private fun plain(text: String): String = text.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")

/**
 * Whether pressing a control with this name is something grave that the person's own words do
 * not ask for. A grave word counts when it starts a word of the name. It is asked for when the
 * task has a word for that kind of step: a person who says "buy the kettle" has asked for "Pay".
 *
 * This reads English only and goes by names, so it misses a grave control with a mild name.
 * It is one net under the model, not the only one.
 */
fun outsideTheJob(name: String, task: String): Boolean {
    val said = " " + plain(name)
    val asked = " " + plain(task)
    return GRAVE.any { kind -> kind.names.any { " $it" in said } && kind.asks.none { " $it" in asked } }
}
