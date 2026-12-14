package es.ulpgc.pamn.dominio.backend.domain.course;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CourseOrderTest {

    @Test
    void sortParameterAcceptsDateAndRating() {
        assertEquals(Optional.of(CourseSort.DATE), CourseSort.fromParameter("date"));
        assertEquals(Optional.of(CourseSort.RATING), CourseSort.fromParameter("rating"));
    }

    @Test
    void sortParameterIgnoresSurroundingSpaces() {
        assertEquals(Optional.of(CourseSort.RATING), CourseSort.fromParameter("  rating "));
    }

    @Test
    void sortParameterIsEmptyForNullBlankUppercaseOrUnknownValues() {
        for (String raw : new String[]{null, "", "   ", "DATE", "Rating", "price", "date rating"}) {
            assertEquals(Optional.empty(), CourseSort.fromParameter(raw), String.valueOf(raw));
        }
    }

    @Test
    void directionParameterAcceptsDescAndAsc() {
        assertEquals(Optional.of(SortDirection.DESC), SortDirection.fromParameter("desc"));
        assertEquals(Optional.of(SortDirection.ASC), SortDirection.fromParameter("asc"));
    }

    @Test
    void directionParameterIgnoresSurroundingSpaces() {
        assertEquals(Optional.of(SortDirection.ASC), SortDirection.fromParameter(" asc  "));
    }

    @Test
    void directionParameterIsEmptyForNullBlankUppercaseOrUnknownValues() {
        for (String raw : new String[]{null, "", "   ", "DESC", "Asc", "up", "asc desc"}) {
            assertEquals(Optional.empty(), SortDirection.fromParameter(raw), String.valueOf(raw));
        }
    }

    @Test
    void theDefaultOrderIsDateDescending() {
        assertEquals(new CourseOrder(CourseSort.DATE, SortDirection.DESC), CourseOrder.DEFAULT);
    }

    @Test
    void anOrderNeedsASortAndADirection() {
        assertThrows(NullPointerException.class, () -> new CourseOrder(null, SortDirection.DESC));
        assertThrows(NullPointerException.class, () -> new CourseOrder(CourseSort.DATE, null));
    }
}
