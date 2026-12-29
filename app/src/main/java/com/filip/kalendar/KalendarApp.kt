package com.filip.kalendar

import android.app.Application
import com.filip.kalendar.data.KalendarDb
import com.filip.kalendar.data.Repository
import com.filip.kalendar.sync.AccountStore
import com.filip.kalendar.sync.GoogleAuth
import com.filip.kalendar.sync.SyncEngine
import com.filip.kalendar.sync.SyncScheduler

/** Ručni DI: jedna instanca svega, dostupna i UI-ju i pozadinskom workeru. */
class KalendarApp : Application() {
    val db by lazy { KalendarDb.create(this) }
    val account by lazy { AccountStore(this) }
    val auth by lazy { GoogleAuth(this) }
    val scheduler by lazy { SyncScheduler(this, account) }
    val syncEngine by lazy { SyncEngine(db, account, auth) }
    val repository by lazy { Repository(db.dao(), account, scheduler) }
}
