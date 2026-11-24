package com.example.automotriz.repository;

import com.example.automotriz.entity.OrdenEmpleadoEntity;
import com.example.automotriz.entity.OrdenEmpleadoId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OrdenEmpleadoRepository extends JpaRepository<OrdenEmpleadoEntity, OrdenEmpleadoId> {

    // idEmpleado, nombre, codigo, rol, ingreso, salida, montoTotal (una fila por orden atendida)
    @Query("select e.idEmpleado, e.nombre, e.codigo, e.rol, o.fechaHoraIngreso, o.fechaHoraSalida, o.montoTotal " +
            "from OrdenEmpleadoEntity oe join oe.empleado e join oe.orden o " +
            "where o.estado = 'FINALIZADA' " +
            "and o.fechaHoraSalida >= :desde and o.fechaHoraSalida < :hasta")
    List<Object[]> atencionesPorEmpleado(@Param("desde") LocalDateTime desde,
                                         @Param("hasta") LocalDateTime hasta);
}