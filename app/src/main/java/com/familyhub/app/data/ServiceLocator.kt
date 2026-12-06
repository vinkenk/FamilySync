package com.familyhub.app.data

/** Minimal manual dependency injection: one instance of each repository. */
object ServiceLocator {
    val authRepository by lazy { AuthRepository() }
    val familyRepository by lazy { FamilyRepository() }
    val calendarRepository by lazy { CalendarRepository() }
    val listsRepository by lazy { ListsRepository() }
    val chatRepository by lazy { ChatRepository() }
    val sharedEventsRepository by lazy { SharedEventsRepository() }
    val friendsRepository by lazy { FriendsRepository() }
}
