package com.dailyenglish.study.sync

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import retrofit2.Response

abstract class NetworkBoundResource<ResultType, RequestType>(
    private val scope: CoroutineScope
) {
    private val result = MediatorLiveData<Resource<ResultType>>()

    init {
        result.value = Resource.loading(null)
        scope.launch(Dispatchers.IO) {
            val dbSource = loadFromDb()
            result.addSource(dbSource) { data ->
                result.removeSource(dbSource)
                if (shouldFetch(data)) {
                    fetchFromNetwork()
                } else {
                    result.value = Resource.success(data)
                }
            }
        }
    }

    fun asLiveData(): LiveData<Resource<ResultType>> = result

    protected abstract suspend fun saveCallResult(item: RequestType)
    protected abstract fun loadFromDb(): LiveData<ResultType>
    protected abstract fun createCall(): suspend () -> Response<RequestType>
    protected open fun shouldFetch(data: ResultType?): Boolean = data == null
    protected open fun onFetchFailed() {}

    private fun fetchFromNetwork() {
        scope.launch(Dispatchers.IO) {
            result.postValue(Resource.loading(null))
            try {
                val response = createCall().invoke()
                if (response.isSuccessful()) {
                    response.body()?.let { saveCallResult(it) }
                    result.postValue(Resource.success(loadFromDb().value!!))
                } else {
                    onFetchFailed()
                    result.postValue(Resource.error("Network error: ${response.code()}", loadFromDb().value))
                }
            } catch (e: Exception) {
                onFetchFailed()
                result.postValue(Resource.error(e.message ?: "Unknown error", loadFromDb().value))
            }
        }
    }
}

sealed class Resource<out T>(val data: T?, val message: String?) {
    class Success<T>(data: T) : Resource<T>(data, null)
    class Loading<T>(data: T?) : Resource<T>(data, null)
    class Error<T>(message: String, data: T?) : Resource<T>(data, message)

    companion object {
        fun <T> success(data: T): Resource<T> = Success(data)
        fun <T> loading(data: T?): Resource<T> = Loading(data)
        fun <T> error(message: String, data: T?): Resource<T> = Error(message, data)
    }
}