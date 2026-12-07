package org.itmo.is.lab2.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import org.itmo.is.lab2.entities.Address;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class AddressRepository {

    public Address insert(EntityManager em, Address address) {
        em.persist(address);
        return address;
    }

    public Address update(EntityManager em, Address address) {
        return em.merge(address);
    }

    public List<Address> findAll(EntityManager em) {
        return em.createQuery("SELECT a FROM Address a ORDER BY a.id", Address.class)
                .getResultList();
    }

    public List<Address> findAll(EntityManager em, int offset, int limit) {
        return em.createQuery("SELECT a FROM Address a ORDER BY a.id", Address.class)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public Optional<Address> findById(EntityManager em, Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(Address.class, id));
    }

    public List<Address> findAllByIds(EntityManager em, Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return em.createQuery("SELECT a FROM Address a WHERE a.id IN :ids", Address.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    public boolean deleteById(EntityManager em, Integer id) {
        Address address = em.find(Address.class, id);
        if (address == null) {
            return false;
        }
        em.remove(address);
        return true;
    }

    public long countByLocationId(EntityManager em, Integer locationId) {
        return em.createQuery("SELECT COUNT(a) FROM Address a WHERE a.town.id = :locationId", Long.class)
                .setParameter("locationId", locationId)
                .getSingleResult();
    }

    public List<Integer> findIdsByLocationId(EntityManager em, Integer locationId) {
        return em.createQuery("SELECT a.id FROM Address a WHERE a.town.id = :locationId", Integer.class)
                .setParameter("locationId", locationId)
                .getResultList();
    }

    public List<Address> findAllExceptId(EntityManager em, Integer excludedId) {
        return em.createQuery("SELECT a FROM Address a WHERE a.id <> :excludedId ORDER BY a.id", Address.class)
                .setParameter("excludedId", excludedId)
                .getResultList();
    }

    public List<Address> findAllExceptId(EntityManager em, Integer excludedId, int offset, int limit) {
        return em.createQuery("SELECT a FROM Address a WHERE a.id <> :excludedId ORDER BY a.id", Address.class)
                .setParameter("excludedId", excludedId)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public void insertAll(EntityManager em, List<Address> addresses) {
        if (addresses == null || addresses.isEmpty()) {
            return;
        }
        for (Address address : addresses) {
            em.persist(address);
        }
    }

    public long countAll(EntityManager em) {
        return em.createQuery("SELECT COUNT(a) FROM Address a", Long.class)
                .getSingleResult();
    }
}