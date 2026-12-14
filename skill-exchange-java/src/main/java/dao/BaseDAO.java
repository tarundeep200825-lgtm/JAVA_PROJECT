package dao;

import java.sql.SQLException;
import java.util.List;

/** Generic DAO contract. T is the model class (User, Skill, ...). Same four methods for every table. */
public interface BaseDAO<T> {
    int save(T item) throws SQLException;           // INSERT, returns the new id

    T findById(int id) throws SQLException;         // SELECT one row (null if none)

    List<T> findAll() throws SQLException;          // SELECT all rows

    boolean delete(int id) throws SQLException;     // DELETE, true if a row was removed
}
