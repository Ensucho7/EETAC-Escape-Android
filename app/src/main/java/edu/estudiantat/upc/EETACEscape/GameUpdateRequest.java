package edu.estudiantat.upc.EETACEscape;

public class GameUpdateRequest {
    private Integer errors;
    private Boolean completat;
    private Integer puntuacio;
    private Integer tempsEmprat;
    private Integer pistesUsades;

    public GameUpdateRequest(Integer errors, Boolean completat, Integer puntuacio,
                             Integer tempsEmprat, Integer pistesUsades) {
        this.errors = errors;
        this.completat = completat;
        this.puntuacio = puntuacio;
        this.tempsEmprat = tempsEmprat;
        this.pistesUsades = pistesUsades;
    }
}
