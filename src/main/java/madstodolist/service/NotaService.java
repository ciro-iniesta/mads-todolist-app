package madstodolist.service;

import madstodolist.dto.NotaData;
import madstodolist.model.Nota;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import madstodolist.repository.NotaRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotaService {

    Logger logger = LoggerFactory.getLogger(NotaService.class);

    @Autowired
    private NotaRepository notaRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private ModelMapper modelMapper;

    @Transactional
    public NotaData nuevaNota(Long idTarea, Long idAutor, String texto) {

        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new NotaServiceException("No existe la tarea con id " + idTarea));

        Usuario autor = usuarioRepository.findById(idAutor)
                .orElseThrow(() -> new NotaServiceException("No existe el usuario con id " + idAutor));

        Nota nota = new Nota(texto, tarea, autor);
        nota = notaRepository.save(nota);

        return modelMapper.map(nota, NotaData.class);
    }

    @Transactional
    public NotaData modificarNota(Long idNota, Long idUsuario, String nuevoTexto) {

        Nota nota = notaRepository.findById(idNota)
                .orElseThrow(() -> new NotaServiceException("No existe la nota con id " + idNota));

        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new NotaServiceException("No existe el usuario con id " + idUsuario));

        // Comprobar autorización: solo el autor o un administrador pueden modificar
        if (!nota.getAutor().getId().equals(usuario.getId()) && !usuario.isAdministrador()) {
            throw new NotaServiceException("Usuario no autorizado para modificar esta nota");
        }

        nota.setTexto(nuevoTexto);
        nota = notaRepository.save(nota);

        return modelMapper.map(nota, NotaData.class);
    }

    @Transactional(readOnly = true)
    public NotaData findById(Long idNota) {
        Nota nota = notaRepository.findById(idNota).orElse(null);
        if (nota == null) {
            return null;
        }
        return modelMapper.map(nota, NotaData.class);
    }

    @Transactional
    public void borrarNota(Long idNota, Long idUsuario) {

        Nota nota = notaRepository.findById(idNota)
                .orElseThrow(() -> new NotaServiceException("No existe la nota con id " + idNota));

        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new NotaServiceException("No existe el usuario con id " + idUsuario));

        // Comprobar autorización: solo el autor o un administrador pueden borrar
        if (!nota.getAutor().getId().equals(usuario.getId()) && !usuario.isAdministrador()) {
            throw new NotaServiceException("Usuario no autorizado para borrar esta nota");
        }

        notaRepository.delete(nota);
    }
}