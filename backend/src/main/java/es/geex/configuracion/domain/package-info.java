/**
 * Dominio de Configuración. Sus tipos de valor (listas desplegables, tipos de campo personalizado,
 * fichas personalizables) los usan otros módulos al llamar a la interfaz {@code api}: por ejemplo,
 * Contactos comprueba que la nacionalidad elegida es un valor de {@link
 * es.geex.configuracion.domain.TipoCatalogo#NACIONALIDAD}.
 */
@NamedInterface("dominio")
package es.geex.configuracion.domain;

import org.springframework.modulith.NamedInterface;
