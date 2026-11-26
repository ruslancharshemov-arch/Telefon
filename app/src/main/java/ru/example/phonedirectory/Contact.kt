package ru.example.phonedirectory

data class Contact(
    val id: Long,
    val lastName: String = "",
    val firstName: String = "",
    val patronymic: String = "",
    val phone1: String = "",
    val phone2: String = "",
    val phone3: String = "",
    val phone4: String = "",
    val phone5: String = "",
    val settlement: String = "",
    val street: String = "",
    val house: String = ""
) {
    fun toList(): List<String> = listOf(
        lastName, firstName, patronymic,
        phone1, phone2, phone3, phone4, phone5,
        settlement, street, house
    )

    fun fieldValues(): List<String> = toList()

    fun fullName(): String =
        listOf(lastName, firstName, patronymic).filter { it.isNotBlank() }.joinToString(" ")
}

fun contactFrom(id: Long, values: List<String>): Contact {
    val v = values + List(maxOf(0, 11 - values.size)) { "" }
    return Contact(
        id = id,
        lastName = v[0],
        firstName = v[1],
        patronymic = v[2],
        phone1 = v[3],
        phone2 = v[4],
        phone3 = v[5],
        phone4 = v[6],
        phone5 = v[7],
        settlement = v[8],
        street = v[9],
        house = v[10]
    )
}
