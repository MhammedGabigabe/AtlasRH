package ma.atlasrh.repository;

import ma.atlasrh.entity.Employee;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class EmployeeRepositoryTest {
    @Autowired EmployeeRepository repository;

    @Test void shouldSearchByNameCaseInsensitively() {
        Page<Employee> page = repository.search("NADIA", null, null, PageRequest.of(0, 10));
        assertThat(page.getContent()).extracting(Employee::getMatricule).contains("EMP004");
    }

    @Test void shouldFilterByDepartmentAndPaginateSorted() {
        Page<Employee> page = repository.search("", 1L, null, PageRequest.of(0, 2, Sort.by("lastName").ascending()));
        assertThat(page.getSize()).isEqualTo(2);
        assertThat(page.getContent()).allMatch(employee -> employee.getDepartment().getId().equals(1L));
        assertThat(page.getTotalElements()).isGreaterThanOrEqualTo(3);
    }

    @Test void shouldFindTeamWithPagination() {
        Page<Employee> page = repository.findByManagerId(1L, PageRequest.of(0, 10, Sort.by("lastName")));
        assertThat(page.getContent()).hasSizeGreaterThanOrEqualTo(2);
    }
}
