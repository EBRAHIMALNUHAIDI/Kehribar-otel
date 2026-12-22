package com.kehribar.hotel;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** Opens every page over HTTP and checks that no image, style or script returns 404. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class PagesTest {

    private static final Pattern ASSET = Pattern.compile("(?:src|href)=\"(/assets/[^\"]+)\"");

    @Value("${local.server.port}")
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @ParameterizedTest
    @CsvSource({"/,Rezervasyonu tamamla", "/resepsiyon,Müsait Odalar", "/yonetici,Aylık Toplam Gelir"})
    void pageAndAllItsFilesLoad(String path, String expectedText) throws Exception {
        HttpResponse<String> page = get(path);
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains(expectedText);

        Matcher matcher = ASSET.matcher(page.body());
        int checked = 0;
        while (matcher.find()) {
            assertThat(get(matcher.group(1)).statusCode()).as(matcher.group(1)).isEqualTo(200);
            checked++;
        }
        assertThat(checked).isGreaterThan(2);
    }

    @Test
    void unknownAddressShowsTurkishErrorPage() throws Exception {
        HttpResponse<String> page = get("/olmayan-sayfa");
        assertThat(page.statusCode()).isEqualTo(404);
        assertThat(page.body()).contains("Bu sayfa bulunamadı");
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "text/html,*/*").build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
