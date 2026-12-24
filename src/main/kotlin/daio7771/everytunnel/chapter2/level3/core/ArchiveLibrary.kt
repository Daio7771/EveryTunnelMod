package daio7771.everytunnel.chapter2.level3.core

/**
 * The library of the fourth dimension (F12B): where the player is left after the Past (F12A), a reduced copy of Chapter 1 Level 3's library (the book
 * puzzle) with the corrupted scientist as the Stone Maw. Its map (`tools/map/chapter2/ch2l3/decor.py`, `library`) is an island east of the plan: bookshelves
 * round the walls and in rows, a clearing with the librarian's desk (a U of counters) and a card catalogue, a gap in the north wall for the "Final Level"
 * door (F12C). This file holds the names the map gives it; the puzzle's rules (F12B-2) and the Stone Maw (F12B-3) build on them.
 *
 * The five book spots are fixed places (anchors, kind `book`: the cell a book stands in, on a cart or the catalogue one block up, else on the floor), and the
 * desk has five places the books go back to (kind `book_return`: the cell over its counter). Which spot holds which book is the same every time.
 */
object ArchiveLibrary {

    /** The whole library. */
    const val ZONE = "zone_library"

    /** Where the player appears after the Past, and where a death brings them back: the clearing, facing the desk. */
    const val ARRIVAL_ANCHOR = "library_arrival"

    /** Where the Stone Maw (the corrupted scientist) starts, far from the arrival. */
    const val PALE_HOME_ANCHOR = "library_pale_home"

    /** The silence, in ticks, between the player standing in the library and the white beginning to clear (the end of the Past hands over to it). Placeholder: 2 s. */
    const val ARRIVAL_SILENCE_TICKS = 40

    /** How long the white takes to clear once it begins, in seconds. Placeholder. */
    const val ARRIVAL_CLEAR_SECONDS = 3.0f

    /** How long, in ticks, the Stone Maw hears nothing after the player arrives, so that they can look round. Placeholder: 10 s. */
    const val PALE_GRACE_TICKS = 200

    /** The books the puzzle asks for, and so the number of spots and of places on the desk. */
    const val BOOKS = 5

    /** The anchor of the [n]-th book spot, [n] from 1. */
    fun bookAnchor(n: Int): String {
        require(n in 1..BOOKS) { "no book $n" }
        return "library_book_$n"
    }

    /** The anchor of the [n]-th place on the desk, [n] from 1. */
    fun returnAnchor(n: Int): String {
        require(n in 1..BOOKS) { "no place $n" }
        return "library_return_$n"
    }

    /**
     * What stands after the slash in the counter over the hotbar once [delivered] books are on the desk ("1 / 5"): the first is the honest total, then
     * the corruption of the Past shows in it, a different wrong number each time while the books handed in stay right. Placeholders: the numbers.
     */
    val DENOMINATORS = listOf("5", "3.14\u2026", "999", "-1", "\u221e")

    /** The denominator the counter shows with [delivered] books on the desk (1..[BOOKS]). */
    fun denominator(delivered: Int): String {
        require(delivered in 1..BOOKS) { "no counter for $delivered books" }
        return DENOMINATORS[delivered - 1]
    }

    /** Every anchor the library needs, in a fixed order. */
    fun anchors(): List<String> =
        listOf(ARRIVAL_ANCHOR, PALE_HOME_ANCHOR) + (1..BOOKS).map(::bookAnchor) + (1..BOOKS).map(::returnAnchor)
}
