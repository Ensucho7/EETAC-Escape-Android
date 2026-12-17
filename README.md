# Mínim 2 de DSA · Preguntes freqüents

A EETAC Escape es poden consultar les preguntes freqüents abans d’iniciar sessió. El botó és just a sota de **Crear un compte**. Si ja has entrat al joc, el trobaràs a dalt a la dreta del menú principal amb el nom **FAQs**.

Els dos botons obren [FAQActivity](app/src/main/java/edu/estudiantat/upc/EETACEscape/FAQActivity.java). Cada vegada que s’obre, Retrofit fa un `GET /faqs` i rep una `List<FAQ>`. El `RecyclerView` aprofita el mateix [ListAdapter](app/src/main/java/edu/estudiantat/upc/EETACEscape/ListAdapter.java) que la botiga. Cada fila mostra la pregunta i, a sota, la resposta, l’autor i la data.

## Com provar-ho

1. A la carpeta del backend, executa `mvn compile exec:java` i deixa la terminal oberta.
2. Obre el projecte Android amb Android Studio, selecciona l’emulador i prem **Run**. La versió de depuració apunta a `http://10.0.2.2:8080/dsaApp/`.
3. Prem **Preguntes freqüents**. Hauries de veure cinc preguntes. La primera és «Per a què serveixen els ECTS?».
4. Per provar què passa si falla la connexió, torna enrere, atura el servidor i obre la llista de nou. Quan tornis a engegar el servidor, prem **Torna-ho a provar**.

## Proves al Pixel 6 emulat

Des de la pantalla d’accés s’han pogut llegir les cinc preguntes, tornar enrere i recuperar la llista després de reiniciar el servidor. Queda per provar l’accés amb la sessió ja oberta i la resposta amb una llista buida.

Per executar les proves locals a Windows, fes servir `.\gradlew.bat testDebugUnitTest`. La prova `FAQRequestTest` comprova la petició GET i la lectura dels quatre camps del JSON.

| Accés | Preguntes | Final de la llista | Error de connexió |
|---|---|---|---|
| ![Accés](docs/acces-faqs.png) | ![Llista](docs/faqs.png) | ![Última FAQ](docs/faqs-final.png) | ![Reintent](docs/faqs-error.png) |
