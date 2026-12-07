package org.itmo.is.lab2.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import org.itmo.is.lab2.entities.Person;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class PersonRepository {

    public Person insert(EntityManager em, Person person) {
        em.persist(person);
        return person;
    }

    public void insertAll(EntityManager em, List<Person> persons) {
        if (persons == null || persons.isEmpty()) {
            return;
        }
        for (Person person : persons) {
            em.persist(person);
        }
    }

    public Person update(EntityManager em, Person person) {
        return em.merge(person);
    }

    public List<Person> findAll(EntityManager em) {
        return em.createQuery("SELECT p FROM Person p ORDER BY p.id", Person.class)
                .getResultList();
    }

    public List<Person> findAll(EntityManager em, int offset, int limit) {
        return em.createQuery("SELECT p FROM Person p ORDER BY p.id", Person.class)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public Optional<Person> findById(EntityManager em, Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(Person.class, id));
    }

    public List<Person> findAllByIds(EntityManager em, Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return em.createQuery("SELECT p FROM Person p WHERE p.id IN :ids", Person.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    public boolean deleteById(EntityManager em, Integer id) {
        Person person = em.find(Person.class, id);
        if (person == null) {
            return false;
        }
        em.remove(person);
        return true;
    }

    public long countByLocationId(EntityManager em, Integer locationId) {
        return em.createQuery("SELECT COUNT(p) FROM Person p WHERE p.location.id = :locationId", Long.class)
                .setParameter("locationId", locationId)
                .getSingleResult();
    }

    public List<Integer> findIdsByLocationId(EntityManager em, Integer locationId) {
        return em.createQuery("SELECT p.id FROM Person p WHERE p.location.id = :locationId", Integer.class)
                .setParameter("locationId", locationId)
                .getResultList();
    }

    public List<Person> findAllExceptId(EntityManager em, Integer excludedId) {
        return em.createQuery("SELECT p FROM Person p WHERE p.id <> :excludedId ORDER BY p.id", Person.class)
                .setParameter("excludedId", excludedId)
                .getResultList();
    }

    public List<Person> findAllExceptId(EntityManager em, Integer excludedId, int offset, int limit) {
        return em.createQuery("SELECT p FROM Person p WHERE p.id <> :excludedId ORDER BY p.id", Person.class)
                .setParameter("excludedId", excludedId)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public boolean existsByPassportID(EntityManager em, String passportID) {
        Long count = em.createQuery(
                        "SELECT COUNT(p) FROM Person p WHERE p.passportID = :passportID",
                        Long.class
                )
                .setParameter("passportID", passportID)
                .getSingleResult();
        return count != null && count > 0;
    }

    public boolean existsByPassportIDAndIdNot(EntityManager em, String passportID, Integer excludedId) {
        Long count = em.createQuery(
                        "SELECT COUNT(p) FROM Person p WHERE p.passportID = :passportID AND p.id <> :excludedId",
                        Long.class
                )
                .setParameter("passportID", passportID)
                .setParameter("excludedId", excludedId)
                .getSingleResult();
        return count != null && count > 0;
    }

    public long countAll(EntityManager em) {
        return em.createQuery("SELECT COUNT(p) FROM Person p", Long.class)
                .getSingleResult();
    }
}