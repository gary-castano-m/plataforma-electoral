-- Un lider puede volver a entregar una hoja que ya habia entregado. Esos registros se guardan y se marcan
-- como duplicados al consultar, en lugar de rechazarlos: asi queda a la vista que la hoja venia repetida.
drop index apoyo_confirmado_unico_por_lider;
