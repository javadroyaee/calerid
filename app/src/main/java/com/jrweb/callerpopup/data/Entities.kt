package com.jrweb.callerpopup.data

import androidx.room.*

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val colorHex: String
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val phoneNormalized: String,
    val rawPhone: String,
    val name: String,
    val tagId: Int?
)

@Entity(
    tableName = "customer_fields",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["phoneNormalized"],
            childColumns = ["customerPhone"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("customerPhone")]
)
data class CustomerFieldEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val customerPhone: String,
    val fieldKey: String,
    val fieldValue: String
)

data class CustomerFullDetails(
    @Embedded val customer: CustomerEntity,
    @Relation(parentColumn = "tagId", entityColumn = "id")
    val tag: TagEntity?,
    @Relation(parentColumn = "phoneNormalized", entityColumn = "customerPhone")
    val fields: List<CustomerFieldEntity>
)
