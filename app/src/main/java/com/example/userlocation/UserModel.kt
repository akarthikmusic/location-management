package com.example.userlocation

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey

class LocationData : RealmObject {
    @PrimaryKey
    var id: String = ""
    var latitude: Double = 0.0
    var longitude: Double = 0.0
    var timestamp: Long = 0L
    var userId: String = ""

    constructor()

    constructor(lat: Double, lng: Double, user_id: String) {
        this.id = System.currentTimeMillis().toString() + "_" + (Math.random() * 10000).toLong()
        this.latitude = lat
        this.longitude = lng
        this.timestamp = System.currentTimeMillis()
        this.userId = user_id
    }
}

class User : RealmObject {
    @PrimaryKey
    var id: String = ""
    var email: String = ""
    var name: String = ""
    var password: String = ""

    constructor()

    constructor(email: String, name: String, password: String) {
        this.id = System.currentTimeMillis().toString()
        this.email = email
        this.name = name
        this.password = password
    }
}