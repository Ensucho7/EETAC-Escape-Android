package edu.estudiantat.upc.EETACEscape;

public class EctsPurchaseRequest {
    private final String packId;

    public EctsPurchaseRequest(String packId) {
        this.packId = packId;
    }

    public String getPackId() { return packId; }
}
