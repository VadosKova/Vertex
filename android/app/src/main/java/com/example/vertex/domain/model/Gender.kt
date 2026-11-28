package com.example.vertex.domain.model

/** Значення збігаються з User.Gender на сервері ("male" / "female"). */
enum class Gender(val apiValue: String) { MALE("male"), FEMALE("female") }
