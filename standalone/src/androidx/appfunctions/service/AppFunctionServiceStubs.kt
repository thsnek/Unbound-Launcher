package androidx.appfunctions.service

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class AppFunction(val isDescribedByKDoc: Boolean = false)

class AppFunctionConfiguration private constructor() {
    interface Provider {
        fun getAppFunctionConfiguration(): AppFunctionConfiguration
    }

    class Builder {
        fun <T : Any> addEnclosingClassFactory(
            enclosingClass: Class<T>,
            factory: () -> T
        ): Builder = this

        fun build(): AppFunctionConfiguration = AppFunctionConfiguration()
    }
}
