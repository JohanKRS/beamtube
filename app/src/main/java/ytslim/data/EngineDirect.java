package ytslim.data;

import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.youtubeapi.browse.v2.BrowseService2Wrapper;
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.BaseMediaGroup;
import com.liskovsoft.youtubeapi.playlist.PlaylistServiceWrapper;
import com.liskovsoft.youtubeapi.service.YouTubeSignInService;
import com.liskovsoft.youtubeapi.service.internal.FormatInfoWrapper;
import com.liskovsoft.youtubeapi.track.TrackingService;
import com.liskovsoft.youtubeapi.utils.UtilsService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import kotlin.Pair;

/**
 * Chamadas síncronas diretas ao motor, evitando o {@code RxHelper} (pool fixo de 2–4 threads com
 * ida e volta pela thread principal) nos métodos em que a interface pública só expõe {@code *Observe},
 * e enviando o progresso de um vídeo já resolvido sem repetir {@code getFormatInfo}.
 *
 * Em Java porque algumas classes do motor são {@code internal} em Kotlin (como {@link EngineSearch}
 * e {@link EngineWarm}). Todas bloqueiam: chamar sempre fora da thread principal.
 */
final class EngineDirect {
    private EngineDirect() {
    }

    static MediaGroup myPlaylists() {
        YouTubeSignInService.instance().checkAuth();
        return BrowseService2Wrapper.INSTANCE.getMyPlaylists();
    }

    static List<MediaGroup> channel(String channelId) {
        return channel(channelId, null, null);
    }

    static List<MediaGroup> channel(MediaItem item) {
        return channel(item.getChannelId(), item.getTitle(), item.getParams());
    }

    private static List<MediaGroup> channel(String channelId, String title, String params) {
        YouTubeSignInService.instance().checkAuth();
        String canonicalId = UtilsService.canonicalChannelId(channelId);
        if (YouTubeHelper.isGridChannel(canonicalId)) {
            MediaGroup gridChannel = BrowseService2Wrapper.INSTANCE.getGridChannel(canonicalId, params);
            if (gridChannel instanceof BaseMediaGroup && !gridChannel.isEmpty()) {
                ((BaseMediaGroup) gridChannel).setTitle(title);
                return Collections.singletonList(gridChannel);
            }
        }
        Pair<List<MediaGroup>, String> result = BrowseService2Wrapper.INSTANCE.getChannel(canonicalId, params);
        return firstBatch(result);
    }

    /** Mesma primeira entrega do {@code YouTubeContentService.emitGroupsPartial}. */
    private static List<MediaGroup> firstBatch(Pair<List<MediaGroup>, String> result) {
        if (result == null) return Collections.emptyList();
        List<MediaGroup> groups = result.getFirst();
        String nextKey = result.getSecond();
        while (groups != null && !groups.isEmpty()) {
            List<MediaGroup> collector = new ArrayList<>();
            for (MediaGroup group : groups) {
                if (group == null) continue;
                if (group.isEmpty()) {
                    if (!collector.isEmpty()) return collector;
                    List<MediaGroup> sections = BrowseService2Wrapper.INSTANCE.continueEmptyGroup(group);
                    if (sections != null && !sections.isEmpty()) return sections;
                } else {
                    collector.add(group);
                }
            }
            if (!collector.isEmpty()) return collector;
            if (nextKey == null) break;
            Pair<List<MediaGroup>, String> next =
                    BrowseService2Wrapper.INSTANCE.continueSectionList(nextKey, groups.get(0).getType());
            groups = next != null ? next.getFirst() : null;
            nextKey = next != null ? next.getSecond() : null;
        }
        return Collections.emptyList();
    }

    static void addToPlaylist(String playlistId, String videoId) {
        YouTubeSignInService.instance().checkAuth();
        PlaylistServiceWrapper.instance().addToPlaylist(playlistId, videoId);
    }

    static void savePlaylist(String playlistId) {
        YouTubeSignInService.instance().checkAuth();
        PlaylistServiceWrapper.instance().savePlaylist(playlistId);
    }

    static void updateHistoryPosition(MediaItemFormatInfo info, float positionSec) {
        YouTubeSignInService.instance().checkAuth();
        FormatInfoWrapper.syncWithAuthInfoIfNeeded(info);
        TrackingService.instance().updateWatchTime(
                info.getVideoId(),
                positionSec,
                Helpers.parseFloat(info.getLengthSeconds()),
                info.getEventId(),
                info.getVisitorMonitoringData(),
                info.getOfParam()
        );
    }
}
