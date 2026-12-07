package org.itmo.is.lab2.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import org.itmo.is.lab2.entities.ImportHistory;

import java.util.List;

@ApplicationScoped
public class ImportHistoryRepository {

    public ImportHistory insert(EntityManager em, ImportHistory importHistory) {
        em.persist(importHistory);
        return importHistory;
    }

    public List<ImportHistory> findAll(EntityManager em, int offset, int limit) {
        return em.createQuery("SELECT ih FROM ImportHistory ih ORDER BY ih.createdAt DESC, ih.id DESC", ImportHistory.class)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public long countAll(EntityManager em) {
        return em.createQuery("SELECT COUNT(ih) FROM ImportHistory ih", Long.class)
                .getSingleResult();
    }

    public List<ImportHistory> findAllByUserId(EntityManager em, Integer userId, int offset, int limit) {
        return em.createQuery("SELECT ih FROM ImportHistory ih WHERE ih.user.id = :userId ORDER BY ih.createdAt DESC, ih.id DESC", ImportHistory.class)
                .setParameter("userId", userId)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public long countAllByUserId(EntityManager em, Integer userId) {
        return em.createQuery("SELECT COUNT(ih) FROM ImportHistory ih WHERE ih.user.id = :userId", Long.class)
                .setParameter("userId", userId)
                .getSingleResult();
    }
}