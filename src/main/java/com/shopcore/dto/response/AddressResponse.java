package com.shopcore.dto.response;

public record AddressResponse(
        Long id,
        String fullName,
        String line1,
        String line2,
        String city,
        String state,
        String postalCode,
        String country,
        String phone,
        Boolean isDefault) {

    /** One-line snapshot text stored on orders at checkout. */
    public String toShippingText() {
        StringBuilder sb = new StringBuilder();
        sb.append(fullName).append(", ").append(line1);
        if (line2 != null && !line2.isBlank()) {
            sb.append(", ").append(line2);
        }
        sb.append(", ").append(city).append(", ").append(state)
                .append(" ").append(postalCode)
                .append(", ").append(country)
                .append(", Ph: ").append(phone);
        return sb.toString();
    }
}
