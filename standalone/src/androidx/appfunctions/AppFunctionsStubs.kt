package androidx.appfunctions

import android.content.Context

interface AppFunctionContext {
    val context: Context
}

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class AppFunctionSerializable(val isDescribedByKDoc: Boolean = false)
