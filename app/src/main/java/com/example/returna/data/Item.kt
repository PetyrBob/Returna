package com.example.returna.data

enum class ItemStatus(val label: String) {
    LOST("Lost"),
    FOUND("Found"),
    CLAIMED("Returned")
}

enum class Category(val label: String) {
    ELECTRONICS("Electronics"),
    KEYS("Keys"),
    WALLET("Wallet"),
    CLOTHING("Clothing"),
    BOOKS("Books"),
    OTHER("Other")
}

/** A lost or found post, stored in the Supabase "items" table. */
data class Item(
    val id: Long,
    val title: String,
    val description: String,
    val category: Category,
    /** Current status. Becomes CLAIMED once the item is recovered. */
    val status: ItemStatus,
    /** What the item was originally reported as (LOST or FOUND). */
    val reportedAs: ItemStatus,
    val location: String,
    /** Day the item was lost/found (UTC midnight, as returned by the DatePicker). */
    val dateMillis: Long,
    /** Public URL of the photo in Supabase Storage, if one was added. */
    val imageUrl: String?,
    val ownerId: String,
    val ownerName: String,
    val createdAt: Long
)
