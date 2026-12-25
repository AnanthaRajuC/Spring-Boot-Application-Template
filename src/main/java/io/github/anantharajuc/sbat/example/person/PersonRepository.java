package io.github.anantharajuc.sbat.example.person;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Every query loads the address and its coordinates in the same statement.
 */
public interface PersonRepository extends JpaRepository<Person, Long>
{
	@Override
	@EntityGraph(attributePaths={"address", "address.geo"})
	Page<Person> findAll(Pageable pageable);

	@EntityGraph(attributePaths={"address", "address.geo"})
	Page<Person> findByCreatedBy(String createdBy, Pageable pageable);

	Optional<Person> findByIdAndCreatedBy(Long id, String createdBy);
}
