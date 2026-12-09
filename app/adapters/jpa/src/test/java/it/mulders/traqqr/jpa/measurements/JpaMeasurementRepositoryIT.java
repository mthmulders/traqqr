package it.mulders.traqqr.jpa.measurements;

import static it.mulders.traqqr.domain.fakes.MeasurementFaker.createMeasurement;
import static it.mulders.traqqr.domain.fakes.MeasurementFaker.createMeasurementWithLocation;
import static it.mulders.traqqr.domain.fakes.VehicleFaker.createVehicle;

import it.mulders.traqqr.domain.measurements.Measurement;
import it.mulders.traqqr.domain.measurements.Source;
import it.mulders.traqqr.domain.measurements.spi.MeasurementRepository;
import it.mulders.traqqr.domain.shared.Pagination;
import it.mulders.traqqr.jpa.AbstractJpaRepositoryTest;
import java.time.OffsetDateTime;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class JpaMeasurementRepositoryIT extends AbstractJpaRepositoryTest<MeasurementRepository, JpaMeasurementRepository> {
    @BeforeEach
    void prepare() {
        prepare(em -> new JpaMeasurementRepository(em, measurementMapper));
    }

    @Test
    void should_save_measurement() {
        // Arrange
        var vehicle = createVehicle();
        persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
        var measurement = createMeasurement(vehicle);

        // Act
        runTransactional(() -> repository.save(measurement));

        // Assert
        assertThat(repository.findByVehicle(vehicle)).hasSize(1).allSatisfy(found -> {
            assertThat(found.measurementTimestamp()).isEqualTo(measurement.measurementTimestamp());
            assertThat(found.registrationTimestamp()).isEqualTo(measurement.registrationTimestamp());
            assertThat(found.odometer()).isEqualTo(measurement.odometer());
            assertThat(found.location()).isEqualTo(measurement.location());
            assertThat(found.battery()).isEqualTo(measurement.battery());
        });
    }

    @Test
    void should_save_measurement_without_id() {
        // Arrange
        var vehicle = createVehicle();
        persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
        var measurement = new Measurement(
                null,
                OffsetDateTime.now().minusDays(1),
                OffsetDateTime.now().minusDays(1).minusSeconds(5),
                1_000,
                new Measurement.Battery((byte) 80),
                new Measurement.Location(55.0, 6.0),
                Source.API,
                vehicle);

        // Act
        runTransactional(() -> repository.save(measurement));

        // Assert
        assertThat(repository.findByVehicle(vehicle)).hasSize(1).allSatisfy(found -> {
            assertThat(found.measurementTimestamp()).isEqualTo(measurement.measurementTimestamp());
            assertThat(found.registrationTimestamp()).isEqualTo(measurement.registrationTimestamp());
            assertThat(found.odometer()).isEqualTo(measurement.odometer());
            assertThat(found.location()).isEqualTo(measurement.location());
            assertThat(found.battery()).isEqualTo(measurement.battery());
        });
    }

    @Test
    void should_find_measurements_for_vehicle() {
        // Arrange
        var vehicle = createVehicle();
        persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
        var measurement1 = createMeasurement(vehicle);
        var measurement2 = createMeasurement(vehicle);

        runTransactional(() -> {
            repository.save(measurement1);
            repository.save(measurement2);
        });

        // Act
        var measurements = repository.findByVehicle(vehicle);

        // Assert
        assertThat(measurements).hasSize(2).allSatisfy(found -> {
            assertThat(found.vehicle().code()).isEqualTo(vehicle.code());
        });
    }

    @Test
    void should_find_paginated_measurements_for_vehicle() {
        // Arrange
        var vehicle = createVehicle();
        persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
        var measurement1 = createMeasurement(vehicle);
        var measurement2 = createMeasurement(vehicle);
        var measurement3 = createMeasurement(vehicle);
        var measurement4 = createMeasurement(vehicle);
        var measurement5 = createMeasurement(vehicle);

        runTransactional(() -> {
            repository.save(measurement1);
            repository.save(measurement2);
            repository.save(measurement3);
            repository.save(measurement4);
            repository.save(measurement5);
        });

        // Act
        var measurements = repository.findByVehicle(vehicle, new Pagination(2, 2));

        // Assert
        assertThat(measurements).hasSize(2).allSatisfy(found -> {
            assertThat(found.vehicle().code()).isEqualTo(vehicle.code());
        });
    }

    @Test
    void should_count_measurements_for_vehicle() {
        // Arrange
        var vehicle = createVehicle();
        persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
        var measurement = createMeasurement(vehicle);

        runTransactional(() -> repository.save(measurement));

        // Act
        var result = repository.countByVehicle(vehicle);

        // Assert
        assertThat(result).isEqualTo(1);
    }

    @Test
    void should_remove_measurement() {
        // Arrange
        var vehicle = createVehicle();
        persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
        var measurement = createMeasurement(vehicle);
        runTransactional(() -> repository.save(measurement));

        // Act
        runTransactional(() -> repository.removeMeasurement(measurement));

        // Assert
        assertThat(repository.findByVehicle(vehicle)).isEmpty();
    }

    @Test
    void should_retrieve_measurement_with_location_description() {
        // Arrange
        var vehicle = createVehicle();
        persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
        var location = new Measurement.Location(55.0, 6.0, "Somewhere");
        var measurement = createMeasurementWithLocation(vehicle, location);
        runTransactional(() -> repository.save(measurement));

        // Act
        var measurements = repository.findByVehicle(vehicle);

        // Assert
        assertThat(measurements).hasSize(1).allSatisfy(found -> {
            assertThat(found.location().description()).isEqualTo(location.description());
        });
    }

    @Nested
    class FindOldestMeasurementsWithoutLocationDescription {
        @Test
        void should_find_measurements_without_location_description() {
            // Arrange
            var vehicle = createVehicle();
            persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
            var location = new Measurement.Location(55.0, 6.0, "Somewhere");
            var measurementWithLocation = createMeasurementWithLocation(vehicle, location);

            runTransactional(() -> {
                repository.save(createMeasurement(vehicle));
                repository.save(createMeasurement(vehicle));
                repository.save(measurementWithLocation);
            });

            // Act
            var measurements = repository.findOldestMeasurementsWithoutLocationDescription();

            // Assert
            assertThat(measurements)
                    .allSatisfy(measurement ->
                            assertThat(measurement.location().description()).isNullOrEmpty());
        }

        @Test
        void should_not_find_more_measurements_than_limit() {
            // Arrange
            var vehicle = createVehicle();
            persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
            IntStream.range(0, 150).forEach(i -> {
                runTransactional(() -> repository.save(createMeasurement(vehicle)));
            });

            // Act
            var measurements = repository.findOldestMeasurementsWithoutLocationDescription();
            var measurementsForVehicle = measurements.stream()
                    .filter(m -> m.vehicle().equals(vehicle))
                    .toList();

            // Assert
            assertThat(measurementsForVehicle).hasSizeLessThanOrEqualTo(100);
        }
    }

    @Test
    void should_find_latest_measurement_for_vehicle_if_present() {
        // Arrange
        var vehicle = createVehicle();
        persist(vehicleMapper.vehicleToVehicleEntity(vehicle));
        var measurement = createMeasurement(vehicle);
        runTransactional(() -> repository.save(measurement));

        // Act
        var result = repository.findMostRecentByVehicle(vehicle);

        // Assert
        assertThat(result).hasValueSatisfying(m -> assertThat(m.vehicle()).isEqualTo(vehicle));
    }

    @Test
    void find_latest_measurement_for_vehicle_should_not_fail_if_non_present() {
        // Arrange
        var vehicle = createVehicle();
        persist(vehicleMapper.vehicleToVehicleEntity(vehicle));

        // Act
        var result = repository.findMostRecentByVehicle(vehicle);

        // Assert
        assertThat(result).isEmpty();
    }
}
