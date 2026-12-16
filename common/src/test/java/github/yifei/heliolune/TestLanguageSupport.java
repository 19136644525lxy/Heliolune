package github.yifei.heliolune;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;
import net.minecraft.util.Unit;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Loads a Heliolune language file into an isolated Language instance for tests. */
public final class TestLanguageSupport {
    private TestLanguageSupport() {
    }

    public static Language load(String locale) {
        Map<String, String> strings = new HashMap<>();
        String path = "/assets/heliolune/lang/" + locale + ".json";
        try (InputStream in = TestLanguageSupport.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing test language file " + path);
            }
            Language.loadFromJson(in, strings::put);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Language() {
            @Override
            public String getOrDefault(String elementId, String defaultValue) {
                String value = strings.get(elementId);
                return value != null ? value : Language.DEFAULT_INSTANCE.getOrDefault(elementId, defaultValue);
            }

            @Override
            public boolean has(String elementId) {
                return strings.containsKey(elementId) || Language.DEFAULT_INSTANCE.has(elementId);
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return false;
            }

            @Override
            public FormattedCharSequence getVisualOrder(FormattedText logicalOrderText) {
                return output -> logicalOrderText.visit(
                        (style, contents) -> StringDecomposer.iterateFormatted(contents, style, output)
                                ? Optional.empty()
                                : FormattedText.STOP_ITERATION,
                        Unit.INSTANCE,
                        Style.EMPTY).isPresent();
            }
        };
    }
}
