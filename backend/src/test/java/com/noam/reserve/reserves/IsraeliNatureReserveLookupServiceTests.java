package com.noam.reserve.reserves;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IsraeliNatureReserveLookupServiceTests {

    private final IsraeliNatureReserveLookupService lookupService =
            new IsraeliNatureReserveLookupService(new ObjectMapper(), new ClassPathResource("israeli-nature-reserves.json"));

    @Test
    void loadsTheWholeCatalogWithEachReserveArea() {
        List<IsraeliNatureReserveLookupService.ResolvedNatureReserve> catalog = lookupService.getCatalog();

        // every reserve once, since the seeder skips names that already exist
        assertEquals(30, catalog.size());
        assertEquals(30, catalog.stream().map(IsraeliNatureReserveLookupService.ResolvedNatureReserve::officialName).distinct().count());

        IsraeliNatureReserveLookupService.ResolvedNatureReserve telDan = catalog.get(0);
        assertEquals("Tel Dan Nature Reserve", telDan.officialName());
        assertEquals("Upper Galilee", telDan.region());
        assertEquals(33.2380, telDan.area().getMinLatitude());
        assertEquals(35.6740, telDan.area().getMaxLongitude());
    }
}
