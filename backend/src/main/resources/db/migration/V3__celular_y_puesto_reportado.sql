-- Opcionales: con nombre y cedula basta.
alter table apoyo
    add column celular text check (celular <> ''),
    -- El puesto que la persona dijo o escribio. El oficial lo da la Registraduria y va aparte.
    add column puesto_reportado text check (puesto_reportado <> '');
