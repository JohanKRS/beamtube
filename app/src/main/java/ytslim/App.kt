package ytslim

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.util.Log
import androidx.profileinstaller.ProfileVerifier
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ytslim.data.AppIcons
import ytslim.data.AppScope
import ytslim.data.Engine
import ytslim.data.EngineWarmup
import ytslim.data.FirstRun
import ytslim.data.SettingsRepository
import ytslim.data.TvPlaybackNetwork
import ytslim.data.Users
import ytslim.player.AccessibilityRebind
import ytslim.player.ScreenOffService
import ytslim.ui.Accents
import ytslim.ui.AppLanguage
import ytslim.ui.ImageHttp
import ytslim.ui.Backgrounds
import ytslim.ui.tv.TvLayouts

class App : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        AppLanguage.init(this)
        AppVisibility.init(this)
        val tv = isTv()
        TvPlaybackNetwork.init(this, tv)
        Engine.init(this)
        // Antes dos dados de cada usuário: eles ficam na pasta e nas preferências do usuário aberto.
        Users.init(this)
        SettingsRepository.init(this)
        FirstRun.init(this)
        AppIcons.init(this)
        AppScope.launch(Dispatchers.IO) { AppIcons.settleDefault(getSharedPreferences("look", MODE_PRIVATE)) }
        Accents.init(this)
        TvLayouts.init(this)
        AppScope.launch { SettingsRepository.dropOldExplore() }
        // De volta ao app (a TV ligou de novo, outro app fechou): o token do YouTube e o da conta podem
        // ter vencido, e o primeiro vídeo esperaria por eles. O que ainda vale não é refeito.
        AppScope.launch { AppVisibility.returns.collect { if (Users.current.value != null) EngineWarmup.start() } }
        Backgrounds.init(this, tv)
        if (tv) keepScreenOffServiceBound() else AppScope.launch(Dispatchers.IO) { removeScreenOffService() }
        logCompilation()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.onAppConfigurationChanged(this, newConfig)
    }

    /** As miniaturas e as fotos dos canais vêm pelo carregador do app ([ImageHttp]). */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageHttp.newImageLoader(context)

    /**
     * Se o Android já compilou o app com o perfil (ver baseline-prof.txt). Depois de cada atualização
     * ele volta a rodar sem compilar até o aparelho ficar parado um tempo; isto diz em que pé está
     * (tag BeamTube), para não medir desempenho num app ainda sem compilar.
     */
    private fun logCompilation() {
        AppScope.launch {
            delay(10_000)
            // Sem segurar uma thread esperando: a resposta só vem depois que o ProfileInstaller roda.
            // Com o get() numa thread do Dispatchers.IO, cada App que nunca recebe a resposta (nos
            // testes do Robolectric, um por teste) prendia uma das 64 threads, até não sobrar nenhuma
            // para o DataStore e os testes pararem (o CI do #26 travou assim).
            val status = ProfileVerifier.getCompilationStatusAsync()
            status.addListener({
                runCatching {
                    val result = status.get()
                    Log.i(
                        "BeamTube",
                        "compilation: compiled with profile ${result.isCompiledWithProfile}, " +
                            "profile waiting for compilation ${result.hasProfileEnqueuedForCompilation()}, " +
                            "install result ${result.profileInstallResultCode}",
                    )
                }
            }, Runnable::run)
        }
    }

    /**
     * O serviço do botão YouTube volta desconectado depois de uma atualização do app, e o Android não
     * o religa sozinho (medido na TCL do Johan, 2026-11-14): confere quando o processo sobe e cada vez
     * que o app volta para a tela ([AccessibilityRebind]).
     */
    private fun keepScreenOffServiceBound() {
        AppScope.launch { AccessibilityRebind.ensure(this@App, "app started") }
        AppScope.launch { AppVisibility.returns.collect { AccessibilityRebind.ensure(this@App, "app shown") } }
    }

    /**
     * Desligar no fim dos vídeos é só da TV: no celular e no tablet o serviço de Acessibilidade
     * sai da lista do sistema, em vez de ficar lá sem uso.
     */
    private fun removeScreenOffService() {
        val component = ComponentName(this, ScreenOffService::class.java)
        if (packageManager.getComponentEnabledSetting(component) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) return
        packageManager.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
    }
}
