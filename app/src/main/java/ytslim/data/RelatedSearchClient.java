package ytslim.data;

import com.liskovsoft.googlecommon.common.converters.gson.GsonConverterFactory;
import com.liskovsoft.googlecommon.common.helpers.DefaultHeaders;
import com.liskovsoft.googlecommon.common.locale.LocaleManager;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.youtubeapi.common.helpers.AppClient;
import com.liskovsoft.youtubeapi.common.helpers.AppConstants;
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.SearchContinuationMediaGroup;
import com.liskovsoft.youtubeapi.next.v2.gen.WatchNextResultContinuation;
import com.liskovsoft.youtubeapi.search.v2.SearchApi;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.CookieJar;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;

/**
 * Consultas automáticas de assunto e título. Uma busca normal usa a conta e pode aparecer no
 * histórico. Aqui o cliente é separado desde a primeira página, inclusive nas continuações.
 * Não alterna a sessão do motor nem tenta com a conta se a consulta pública falhar.
 */
final class RelatedSearchClient {
    private final SearchApi api;

    RelatedSearchClient(OkHttpClient client) {
        api = new Retrofit.Builder()
                .baseUrl("https://www.youtube.com/")
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(SearchApi.class);
    }

    static OkHttpClient guestClient() {
        // Não derivar do cliente do motor. Os interceptores dele acrescentam os dados da conta.
        return new OkHttpClient.Builder()
                .cookieJar(CookieJar.NO_COOKIES)
                .followRedirects(false)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    Request request = chain.request();
                    // A mesma chave pública do aplicativo usada pelo motor no modo convidado.
                    Request guest = new Request.Builder()
                            .url(request.url().newBuilder()
                                    .addQueryParameter("key", AppConstants.API_KEY)
                                    .addQueryParameter("prettyPrint", "false").build())
                            .header("User-Agent", AppClient.TV.getUserAgent())
                            .header("Referer", DefaultHeaders.REFERER)
                            .post(request.body())
                            .build();
                    return chain.proceed(guest);
                })
                .build();
    }

    private static String body(String fields) {
        LocaleManager locale = LocaleManager.instance();
        // O molde do cliente de TV, com o campo do visitante vazio. O construtor normal
        // da busca acrescenta o identificador da sessão mesmo sem Authorization.
        return String.format(Locale.ROOT, AppClient.TV.getBrowseTemplate(),
                locale.getLanguage(), locale.getCountry(), locale.getUtcOffsetMinutes(), "", "", fields);
    }

    private static <T> T load(Call<T> call) throws IOException {
        Response<T> response = call.execute();
        if (!response.isSuccessful() || response.body() == null) {
            if (response.errorBody() != null) response.errorBody().close();
            throw new IOException("Related videos: HTTP " + response.code());
        }
        return response.body();
    }

    List<MediaGroup> first(String fields) throws IOException {
        return EngineSearch.groups(load(api.getSearchResult(body(fields))));
    }

    MediaGroup more(String fields) throws IOException {
        WatchNextResultContinuation page = load(api.continueSearchResult(body(fields)));
        return new SearchContinuationMediaGroup(page);
    }
}
