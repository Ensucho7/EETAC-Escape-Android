package edu.estudiantat.upc.EETACEscape;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import okhttp3.Request;
import okio.Buffer;
import static org.junit.Assert.*;

public class GameUpdateRequestTest {
    @Test public void patchSendsOnlyProvidedFields() throws Exception {
        ApiService api = new Retrofit.Builder().baseUrl("https://example.com/dsaApp/")
                .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService.class);
        Request request = api.updateGame("game1", new GameUpdateRequest(null, null, null, 60, null)).request();
        assertEquals("PATCH", request.method());
        assertEquals("/dsaApp/games/game1", request.url().encodedPath());
        Buffer buffer = new Buffer();
        request.body().writeTo(buffer);
        JsonObject json = new Gson().fromJson(buffer.readUtf8(), JsonObject.class);
        assertEquals(1, json.entrySet().size());
        assertEquals(60, json.get("tempsEmprat").getAsInt());
    }
}
