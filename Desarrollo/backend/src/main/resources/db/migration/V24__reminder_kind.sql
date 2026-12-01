alter table recordatorios
    add column tipo varchar(20);

update recordatorios
   set tipo = 'RECORDATORIO'
 where tipo is null;

alter table recordatorios
    alter column tipo set not null;

alter table recordatorios
    add constraint recordatorios_tipo_check check (tipo in ('CONFIRMACION', 'RECORDATORIO'));

drop index recordatorios_programado_unico;

create unique index recordatorios_programado_unico
    on recordatorios (id_cita, tipo)
    where estado_envio = 'PROGRAMADO';

alter table credenciales_whatsapp
    add column plantilla_confirmacion varchar(120);
