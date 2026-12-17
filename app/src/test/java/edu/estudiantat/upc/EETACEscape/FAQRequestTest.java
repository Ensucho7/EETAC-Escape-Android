package edu.estudiantat.upc.EETACEscape;

import org.junit.Test;
import java.util.List;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.ResponseBody;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import static org.junit.Assert.*;

public class FAQRequestTest {
    @Test public void getFAQsReadsAllFieldsFromArray() throws Exception {
        String json = "[{\"date\":\"2026-12-10\",\"question\":\"Com jugo?\","
                + "\"answer\":\"Tria un nivell.\",\"sender\":\"Laia\"}]";
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            assertEquals("GET", chain.request().method());
            assertEquals("/dsaApp/faqs", chain.request().url().encodedPath());
            return new okhttp3.Response.Builder().request(chain.request())
                    .protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body(ResponseBody.create(MediaType.parse("application/json"), json)).build();
        }).build();
        ApiService api = new Retrofit.Builder().baseUrl("https://example.com/dsaApp/")
                .client(client).addConverterFactory(GsonConverterFactory.create()).build().create(ApiService.class);

        List<FAQ> faqs = api.getFAQs().execute().body();
        assertNotNull(faqs);
        assertEquals(1, faqs.size());
        FAQ faq = faqs.get(0);
        assertEquals("2026-12-10", faq.getDate());
        assertEquals("Com jugo?", faq.getQuestion());
        assertEquals("Tria un nivell.", faq.getAnswer());
        assertEquals("Laia", faq.getSender());
    }
}
