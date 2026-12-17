package github.yifei.heliolune.fabric.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import github.yifei.heliolune.client.HelioluneConfigScreen;

public final class HelioluneFabricModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return HelioluneConfigScreen::new;
    }
}
