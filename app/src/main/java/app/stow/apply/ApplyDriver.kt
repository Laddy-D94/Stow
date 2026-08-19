package app.stow.apply

import app.stow.model.ComponentRef

interface ApplyDriver {
    suspend fun folderCreator(planName: String, apps: List<ComponentRef>): Boolean
    suspend fun gestureFallback(planName: String, apps: List<ComponentRef>): Boolean
    suspend fun mergeInto(planName: String, apps: List<ComponentRef>): Boolean
    suspend fun verify(planName: String, packages: Set<String>): Boolean
}
