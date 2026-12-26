package io.github.chsssssss.moneybook

import android.content.Context
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.UnlockCopy
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 구매를 확인했다는 표시를 빈 파일로 남긴다(ADR-0027).
 * `noBackupFilesDir`에 두어 Google 기기 백업으로 다른 기기에 옮겨지지 않게 한다. 앱의 백업 파일에도 들어가지 않는다.
 */
class FileUnlockCopy(private val context: Context) : UnlockCopy {
    // 폴더를 처음 만드는 일도 디스크 작업이라 쓸 때 연다.
    private val file: File get() = File(context.noBackupFilesDir, FILE_NAME)

    override suspend fun isUnlocked(): Boolean = withContext(Dispatchers.IO) { file.exists() }

    override suspend fun save(isUnlocked: Boolean) = withContext(Dispatchers.IO) {
        try {
            if (isUnlocked) file.createNewFile() else file.delete()
        } catch (e: IOException) {
            // 저장 공간이 없으면 표시를 남기지 못한다. 다음에 스토어에 물어볼 때 다시 남긴다.
        }
        Unit
    }

    private companion object {
        const val FILE_NAME = "unlocked"
    }
}
