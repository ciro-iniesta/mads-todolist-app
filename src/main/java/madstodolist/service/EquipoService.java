package madstodolist.service;

import madstodolist.dto.EquipoData;
import madstodolist.model.Equipo;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.model.Tarea;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Comparator;
import java.util.stream.Collectors;
import java.util.HashSet;

import madstodolist.dto.UsuarioData;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import java.security.SecureRandom;

import madstodolist.dto.InvitacionEquipoData;
import madstodolist.model.InvitacionEquipo;
import madstodolist.repository.InvitacionEquipoRepository;

@Service
public class EquipoService {

    @Autowired
    private EquipoRepository equipoRepository;

    @Autowired
    private ModelMapper modelMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private TareaRepository tareaRepository;

    @Autowired
    private InvitacionEquipoRepository invitacionEquipoRepository;

    private static final String CARACTERES_CODIGO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    public EquipoData crearEquipo(String nombre) {
        return crearEquipo(nombre, null, null, null);
    }

    @Transactional
    public EquipoData crearEquipo(String nombre, String descripcion) {
        return crearEquipo(nombre, descripcion, null, null);
    }

    @Transactional
    public EquipoData crearEquipo(String nombre, String descripcion, Long propietarioId, Integer capacidadMaxima) {
        return crearEquipo(nombre, descripcion, propietarioId, capacidadMaxima, false);
    }

    @Transactional
    public EquipoData crearEquipo(String nombre, String descripcion, Long propietarioId, Integer capacidadMaxima,
            boolean privado) {
        if (nombre == null || nombre.trim().isEmpty()) {
            throw new EquipoServiceException("El nombre del equipo no puede estar vacío");
        }
        if (descripcion != null && descripcion.length() > 255) {
            throw new EquipoServiceException("La descripción no puede superar los 255 caracteres");
        }
        if (capacidadMaxima != null && capacidadMaxima < 2) {
            throw new EquipoServiceException("La capacidad máxima debe ser mayor o igual que 2");
        }

        Equipo equipo = new Equipo(nombre);
        equipo.setDescripcion(descripcion);
        equipo.setCapacidadMaxima(capacidadMaxima);
        equipo.setPrivado(privado);
        if (privado) {
            equipo.setCodigoInvitacion(generarCodigoInvitacion());
        }

        if (propietarioId != null) {
            Usuario propietario = usuarioRepository.findById(propietarioId)
                    .orElseThrow(() -> new EquipoServiceException(
                            "El usuario con id " + propietarioId + " no existe"));
            equipo.setPropietario(propietario);
        }

        equipoRepository.save(equipo);
        return mapToEquipoData(equipo);
    }

    @Transactional(readOnly = true)
    public List<EquipoData> findAllOrdenadoPorNombre() {
        return equipoRepository.findAll().stream()
                .map(this::mapToEquipoData)
                .sorted(Comparator.comparing(EquipoData::getNombre))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public EquipoData recuperarEquipo(Long id) {
        Equipo equipo = equipoRepository.findById(id)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + id + " no existe"));

        return mapToEquipoData(equipo);
    }

    @Transactional
    public void añadirUsuarioAEquipo(Long equipoId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El usuario con id " + usuarioId + " no existe"));

        if (equipo.isPrivado()) {
            throw new EquipoServiceException(
                    "No puedes unirte directamente a un equipo privado sin invitación o código");
        }

        if (equipo.getUsuarios().contains(usuario)) {
            throw new EquipoServiceException(
                    "El usuario con id " + usuarioId
                            + " ya pertenece al equipo con id " + equipoId);
        }

        if (equipo.getCapacidadMaxima() != null
                && equipo.getUsuarios().size() >= equipo.getCapacidadMaxima()) {
            throw new EquipoServiceException("El equipo ya está lleno");
        }

        equipo.addUsuario(usuario);
    }

    @Transactional
    public void unirseAEquipoConCodigo(Long equipoId, Long usuarioId, String codigo) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El usuario con id " + usuarioId + " no existe"));

        if (equipo.isPrivado()) {
            if (codigo == null || codigo.trim().isEmpty()
                    || equipo.getCodigoInvitacion() == null
                    || !equipo.getCodigoInvitacion().equalsIgnoreCase(codigo.trim())) {
                throw new EquipoServiceException("El código de invitación no es válido");
            }
        }

        if (equipo.getUsuarios().contains(usuario)) {
            throw new EquipoServiceException(
                    "El usuario con id " + usuarioId
                            + " ya pertenece al equipo con id " + equipoId);
        }

        if (equipo.getCapacidadMaxima() != null
                && equipo.getUsuarios().size() >= equipo.getCapacidadMaxima()) {
            throw new EquipoServiceException("El equipo ya está lleno");
        }

        equipo.addUsuario(usuario);
    }

    @Transactional(readOnly = true)
    public List<UsuarioData> usuariosEquipo(Long equipoId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        return equipo.getUsuarios().stream()
                .map(usuario -> modelMapper.map(usuario, UsuarioData.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<EquipoData> equiposUsuario(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El usuario con id " + usuarioId + " no existe"));

        return usuario.getEquipos().stream()
                .map(this::mapToEquipoData)
                .sorted(Comparator.comparing(EquipoData::getNombre))
                .collect(Collectors.toList());
    }

    @Transactional
    public void eliminarUsuarioDeEquipo(Long equipoId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El usuario con id " + usuarioId + " no existe"));

        if (!equipo.getUsuarios().contains(usuario)) {
            throw new EquipoServiceException(
                    "El usuario con id " + usuarioId
                            + " no pertenece al equipo con id " + equipoId);
        }

        // Sus tareas asignadas en este equipo quedan sin responsable.
        for (Tarea tarea : tareaRepository.findByEquipoIdAndAsignadoId(equipoId, usuarioId)) {
            tarea.setAsignado(null);
            tarea.setFechaMiDia(null);
        }

        equipo.removeUsuario(usuario);
    }

    @Transactional
    public EquipoData renombrarEquipo(Long equipoId, String nuevoNombre) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        if (nuevoNombre == null || nuevoNombre.trim().isEmpty()) {
            throw new EquipoServiceException(
                    "El nombre del equipo no puede estar vacío");
        }

        equipo.setNombre(nuevoNombre);

        return mapToEquipoData(equipo);
    }

    @Transactional
    public void eliminarEquipo(Long equipoId) {

        if (equipoId == null) {
            throw new EquipoServiceException(
                    "El identificador del equipo no puede ser nulo");
        }

        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        // Desvinculamos a todos los participantes.
        for (Usuario usuario : new HashSet<>(equipo.getUsuarios())) {
            equipo.removeUsuario(usuario);
        }

        // Eliminamos el equipo después de limpiar las relaciones.
        equipoRepository.delete(equipo);
    }

    @Transactional
    public EquipoData actualizarCapacidadMaxima(Long equipoId, Long usuarioId, Integer nuevaCapacidad) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El usuario con id " + usuarioId + " no existe"));

        boolean esAdmin = usuario.isAdministrador();
        boolean esPropietario = equipo.getPropietario() != null
                && equipo.getPropietario().getId().equals(usuarioId);

        if (!esAdmin && !esPropietario) {
            throw new EquipoServiceException(
                    "No tienes permiso para modificar la capacidad máxima de este equipo");
        }

        if (nuevaCapacidad != null) {
            if (nuevaCapacidad < 2) {
                throw new EquipoServiceException(
                        "La capacidad máxima debe ser mayor o igual que 2");
            }
            if (nuevaCapacidad < equipo.getUsuarios().size()) {
                throw new EquipoServiceException(
                        "La capacidad máxima no puede ser menor que el número actual de miembros ("
                                + equipo.getUsuarios().size() + ")");
            }
        }

        equipo.setCapacidadMaxima(nuevaCapacidad);
        return mapToEquipoData(equipo);
    }

    @Transactional
    public EquipoData actualizarPrivacidadEquipo(Long equipoId, Long usuarioId, boolean privado) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El usuario con id " + usuarioId + " no existe"));

        boolean esAdmin = usuario.isAdministrador();
        boolean esPropietario = equipo.getPropietario() != null
                && equipo.getPropietario().getId().equals(usuarioId);

        if (!esAdmin && !esPropietario) {
            throw new EquipoServiceException(
                    "No tienes permiso para modificar la privacidad de este equipo");
        }

        equipo.setPrivado(privado);
        if (privado) {
            if (equipo.getCodigoInvitacion() == null || equipo.getCodigoInvitacion().isEmpty()) {
                equipo.setCodigoInvitacion(generarCodigoInvitacion());
            }
        } else {
            equipo.setCodigoInvitacion(null);
        }

        return mapToEquipoData(equipo);
    }

    @Transactional
    public EquipoData regenerarCodigoInvitacion(Long equipoId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El usuario con id " + usuarioId + " no existe"));

        boolean esAdmin = usuario.isAdministrador();
        boolean esPropietario = equipo.getPropietario() != null
                && equipo.getPropietario().getId().equals(usuarioId);

        if (!esAdmin && !esPropietario) {
            throw new EquipoServiceException(
                    "No tienes permiso para regenerar el código de invitación de este equipo");
        }

        if (!equipo.isPrivado()) {
            throw new EquipoServiceException(
                    "No se puede generar un código de invitación para un equipo público");
        }

        String nuevoCodigo;
        do {
            nuevoCodigo = generarCodigoInvitacion();
        } while (nuevoCodigo.equals(equipo.getCodigoInvitacion()));

        equipo.setCodigoInvitacion(nuevoCodigo);
        return mapToEquipoData(equipo);
    }

    private EquipoData mapToEquipoData(Equipo equipo) {
        EquipoData data = modelMapper.map(equipo, EquipoData.class);
        data.setNumeroMiembros(equipo.getUsuarios() != null ? equipo.getUsuarios().size() : 0);
        return data;
    }

    private String generarCodigoInvitacion() {
        StringBuilder sb = new StringBuilder(5);
        for (int i = 0; i < 5; i++) {
            sb.append(CARACTERES_CODIGO.charAt(RANDOM.nextInt(CARACTERES_CODIGO.length())));
        }
        return sb.toString();
    }

    @Transactional
    public InvitacionEquipoData invitarUsuarioAEquipo(Long equipoId, Long emisorId, String emailDestinatario) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El equipo con id " + equipoId + " no existe"));

        Usuario emisor = usuarioRepository.findById(emisorId)
                .orElseThrow(() -> new EquipoServiceException(
                        "El usuario con id " + emisorId + " no existe"));

        if (!equipo.getUsuarios().contains(emisor)) {
            throw new EquipoServiceException(
                    "Solo los miembros del equipo pueden enviar invitaciones");
        }

        if (emailDestinatario == null || emailDestinatario.trim().isEmpty()) {
            throw new EquipoServiceException("Debes indicar el email del usuario a invitar");
        }

        Usuario destinatario = usuarioRepository.findByEmail(emailDestinatario.trim().toLowerCase())
                .orElseThrow(() -> new EquipoServiceException(
                        "No existe ningún usuario con el email " + emailDestinatario.trim()));

        if (equipo.getUsuarios().contains(destinatario)) {
            throw new EquipoServiceException(
                    "El usuario ya pertenece a este equipo");
        }

        if (invitacionEquipoRepository.existsByEquipoIdAndDestinatarioId(equipoId, destinatario.getId())) {
            throw new EquipoServiceException(
                    "El usuario ya tiene una invitación pendiente para este equipo");
        }

        InvitacionEquipo invitacion = new InvitacionEquipo(equipo, emisor, destinatario);
        invitacionEquipoRepository.save(invitacion);
        return mapToInvitacionData(invitacion);
    }

    @Transactional(readOnly = true)
    public List<InvitacionEquipoData> invitacionesPendientesUsuario(Long usuarioId) {
        return invitacionEquipoRepository.findByDestinatarioIdOrderByFechaCreacionDesc(usuarioId).stream()
                .map(this::mapToInvitacionData)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public long contarInvitacionesPendientes(Long usuarioId) {
        if (usuarioId == null) {
            return 0L;
        }
        return invitacionEquipoRepository.countByDestinatarioId(usuarioId);
    }

    private InvitacionEquipoData mapToInvitacionData(InvitacionEquipo invitacion) {
        InvitacionEquipoData data = new InvitacionEquipoData();
        data.setId(invitacion.getId());
        data.setEquipoId(invitacion.getEquipo().getId());
        data.setEquipoNombre(invitacion.getEquipo().getNombre());
        data.setEmisorId(invitacion.getEmisor().getId());
        data.setEmisorNombre(invitacion.getEmisor().getNombre());
        data.setEmisorEmail(invitacion.getEmisor().getEmail());
        data.setDestinatarioId(invitacion.getDestinatario().getId());
        data.setFechaCreacion(invitacion.getFechaCreacion());
        return data;
    }

    @Transactional
    public void aceptarInvitacion(Long invitacionId, Long usuarioId) {
        InvitacionEquipo invitacion = invitacionEquipoRepository.findById(invitacionId)
                .orElseThrow(() -> new EquipoServiceException(
                        "La invitación con id " + invitacionId + " no existe"));

        if (!invitacion.getDestinatario().getId().equals(usuarioId)) {
            throw new EquipoServiceException(
                    "Solo el destinatario puede aceptar o rechazar su invitación");
        }

        Equipo equipo = invitacion.getEquipo();
        Usuario destinatario = invitacion.getDestinatario();

        if (!equipo.getUsuarios().contains(destinatario)) {
            if (equipo.getCapacidadMaxima() != null
                    && equipo.getUsuarios().size() >= equipo.getCapacidadMaxima()) {
                throw new EquipoServiceException("El equipo ya está lleno");
            }
            equipo.addUsuario(destinatario);
        }

        invitacionEquipoRepository.delete(invitacion);
    }

    @Transactional
    public void rechazarInvitacion(Long invitacionId, Long usuarioId) {
        InvitacionEquipo invitacion = invitacionEquipoRepository.findById(invitacionId)
                .orElseThrow(() -> new EquipoServiceException(
                        "La invitación con id " + invitacionId + " no existe"));

        if (!invitacion.getDestinatario().getId().equals(usuarioId)) {
            throw new EquipoServiceException(
                    "Solo el destinatario puede aceptar o rechazar su invitación");
        }

        invitacionEquipoRepository.delete(invitacion);
    }

    @Transactional
    public EquipoData modificarDescripcionEquipo(Long equipoId, String descripcion) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EquipoServiceException("El equipo con id " + equipoId + " no existe"));
        String limpia = descripcion == null ? null : descripcion.trim();
        if (limpia != null && limpia.length() > 255) {
            throw new EquipoServiceException("La descripción no puede superar los 255 caracteres");
        }
        equipo.setDescripcion(limpia == null || limpia.isEmpty() ? null : limpia);
        return mapToEquipoData(equipo);
    }




}
