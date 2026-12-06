package com.noam.reserve.reserves;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

@Service
public class IsraeliNatureReserveLookupService {

    private final List<CatalogReserve> catalog;

    public IsraeliNatureReserveLookupService() {
        this(new ObjectMapper(), new ClassPathResource("israeli-nature-reserves.json"));
    }

    IsraeliNatureReserveLookupService(ObjectMapper objectMapper, Resource reserveCatalogResource) {
        this.catalog = loadCatalog(objectMapper, reserveCatalogResource);
    }

    public List<ResolvedNatureReserve> getCatalog() {
        return catalog.stream()
                .map(this::toResolvedReserve)
                .toList();
    }

    private List<CatalogReserve> loadCatalog(ObjectMapper objectMapper, Resource reserveCatalogResource) {
        try (InputStream inputStream = reserveCatalogResource.getInputStream()) {
            List<CatalogReserve> loadedCatalog = objectMapper.readValue(inputStream, new TypeReference<>() {});
            return List.copyOf(loadedCatalog);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to load Israeli nature reserve catalog", exception);
        }
    }

    private ResolvedNatureReserve toResolvedReserve(CatalogReserve catalogReserve) {
        AreaBounds area = catalogReserve.area();
        return new ResolvedNatureReserve(
                catalogReserve.officialName(),
                catalogReserve.region(),
                new Area(area.minLatitude(), area.maxLatitude(), area.minLongitude(), area.maxLongitude())
        );
    }

    private record CatalogReserve(
            String officialName,
            String region,
            AreaBounds area
    ) {
    }

    private record AreaBounds(
            double minLatitude,
            double maxLatitude,
            double minLongitude,
            double maxLongitude
    ) {
    }

    public record ResolvedNatureReserve(String officialName, String region, Area area) {
    }
}
