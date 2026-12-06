package com.familyhub.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/** Minimal manual dependency injection: one instance of each repository. */
object ServiceLocator {
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    val authRepository by lazy { AuthRepository(auth, db) }
    val familyRepository by lazy { FamilyRepository(db) }
    val calendarRepository by lazy { CalendarRepository(db) }
    val listsRepository by lazy { ListsRepository(db) }
    val chatRepository by lazy { ChatRepository(db) }
    val sharedEventsRepository by lazy { SharedEventsRepository(db) }
    val friendsRepository by lazy { FriendsRepository(db, calendarRepository) }
}
