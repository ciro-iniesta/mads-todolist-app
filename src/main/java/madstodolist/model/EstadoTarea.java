package madstodolist.model;

// 025 · Columnas del tablero Kanban.
// Se guarda en la BD como texto (EnumType.STRING), igual que Prioridad,
// para que reordenar el enum no corrompa los datos.
public enum EstadoTarea {
    PENDIENTE("Pendiente"),
    EN_CURSO("En curso"),
    HECHA("Hecha");

    private final String etiqueta;

    EstadoTarea(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}