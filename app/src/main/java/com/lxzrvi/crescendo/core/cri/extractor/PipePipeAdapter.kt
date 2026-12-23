package com.lxzrvi.crescendo.core.cri.extractor

import com.lxzrvi.crescendo.core.cri.model.CRIAudioStream

/**
 * PipePipe extractor slot.
 *
 * PipePipeExtractor (InfinityLoop1308/PipePipeExtractor) is a hard fork of NewPipeExtractor that keeps the
 * *same* Java package (`org.schabi.newpipe.extractor`) and is not published to JitPack (every build there
 * fails; PipePipe consumes it via `includeBuild`). Bundling it next to NewPipeExtractor therefore produces
 * duplicate-class errors at dex time. Until it is published under a relocated package this adapter reports
 * itself unavailable and the resolver skips it; [InnerTubeAdapter] is the real secondary extractor.
 *
 * To enable: publish/relocate the fork (e.g. to `dev.pipepipe.extractor`), add the dependency, and implement
 * [extract] exactly like [NewPipeAdapter] (the API is identical).
 */
class PipePipeAdapter : CRIExtractor {
    override val id = "pipepipe"
    override val priority = 2
    override val isAvailable: Boolean = false

    override suspend fun extract(videoId: String): CRIAudioStream =
        throw CRIPermanentException("PipePipe extractor is not bundled in this build")
}
