# Station directory / Directorio de emisoras

## English

DialLane searches 923 Spanish station entries offline. The tuner supplies reception and frequencies. The directory matches station names, aliases and 39 RDS programme identification (PI) codes. Regional stations can share frequencies and PI codes. Six assignments from the earlier directory had conflicting station or regional identities in reception logs and were removed from PI matching. Those entries remain searchable by name.

The UTF-8 file [espana.tsv](../src/main/assets/espana.tsv) has one station per line with five tab-separated fields in this order.

| Field | Contents |
| --- | --- |
| Name | Display name |
| Region | Region or station group |
| Artwork ID | Stable 20-character hexadecimal ID, shared by some regional editions |
| Aliases | Alternative station names separated by vertical bars |
| PI | Verified hexadecimal identifiers separated by vertical bars, or empty |

**Artwork.** When a packaged logo exists, the launcher displays the user’s local override or that logo first. Other stations can use on-air art, saved art, a local WebP or initials. To supply a local image, find the artwork ID in the third field of the Spanish table or the second field (Wikidata QID) in the international table. Place `<id>.webp` in `Android/data/es.sintonia.inicio/files/station-logos/` and restart the app.

**Sources.** The names and groups were adapted from the Spanish categories of TDTChannels. DialLane selected entries, grouped variants and added search aliases and RDS matching. The upstream directory is distributed under Apache 2.0. Station names and brands belong to their owners. [Pinned directory](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/RADIO.md) · [Upstream license](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/LICENSE) · [Upstream notes on logos](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/CONTRIBUTING.md#aviso-legal)

The earlier identification list used Peamux and RNE as references. Each PI assignment shipped here links to an independent reception report or a broadcaster’s technical description. A report documents reception at the given place and date. It does not establish a national frequency. [PI sources by station](rds-pi.tsv) · [Peamux reference](https://data.peamux.com/rds/es) · [APK credits](../src/main/assets/avisos.txt)

## Español

DialLane permite buscar 923 emisoras españolas sin conexión. El sintonizador comunica qué señales recibe y en qué frecuencia. El catálogo identifica las emisoras por nombre, alias y 39 códigos de identificación de programa (PI) del sistema RDS. En los registros de recepción hay seis códigos de la edición anterior que corresponden a distintas emisoras o regiones. Esas fichas conservan la búsqueda por nombre.

El archivo [espana.tsv](../src/main/assets/espana.tsv) está en UTF-8 y contiene una emisora por línea. Las cinco columnas, separadas por tabuladores, son el nombre, la región o grupo, el identificador de imagen, los alias y los códigos PI. Los alias y los códigos pueden contener varios valores separados por una barra vertical. Las ediciones territoriales pueden compartir el identificador de imagen.

**Imágenes.** Cuando hay un logo incluido, la aplicación utiliza el archivo local del usuario o ese logo. Para las demás emisoras puede mostrar la imagen del sintonizador, la guardada en favoritos, un WebP local o las iniciales. Para añadir un WebP propio, busca el identificador en la tercera columna de la tabla española o en la segunda columna (QID de Wikidata) de la internacional. Copia `<id>.webp` en `Android/data/es.sintonia.inicio/files/station-logos/` y reinicia la aplicación.

**Procedencia.** Los nombres y las categorías proceden del directorio español de TDTChannels, publicado bajo Apache 2.0. DialLane seleccionó las emisoras, agrupó variantes y añadió alias e identificación RDS. Los nombres y las marcas pertenecen a sus titulares. [Directorio de origen](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/RADIO.md) · [Licencia de origen](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/LICENSE) · [Aviso sobre logotipos](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/CONTRIBUTING.md#aviso-legal)

La lista inicial de identificación usó Peamux y RNE como referencias. Cada correspondencia PI distribuida incluye una referencia independiente a una escucha o a documentación técnica del emisor. La escucha acredita una recepción en un lugar y una fecha concretos. La frecuencia puede ser distinta en otras zonas. [Fuentes PI por emisora](rds-pi.tsv) · [Referencia de Peamux](https://data.peamux.com/rds/es) · [Créditos del APK](../src/main/assets/avisos.txt)

## International directory and artwork / Directorio internacional e imágenes

The international snapshot uses Wikidata radio-station and network entities, countries, call signs and aliases. Spanish matches retain their original IDs. Entries are organized by country and include stations on several broadcast bands, regional editions and some historical names. Only the local tuner can report which stations are receivable. Select a country in the directory to resolve ambiguous names. [International entries](../src/main/assets/international.tsv) · [Wikidata licensing](https://www.wikidata.org/wiki/Wikidata:Licensing) · [Coverage by country](coverage.tsv)

The five international TSV fields are ISO country code, Wikidata QID, station name, search aliases and packaged image ID (empty when unavailable). Spanish rows retain separate branded images for stations that share a legacy local artwork ID. Their ID, station name and region point to the image collection through [espana-art.tsv](../src/main/assets/espana-art.tsv). Wikimedia Commons filenames were matched through Wikidata logo statements, logo images used by a station’s Wikipedia page, or country-specific Commons radio-logo categories with a unique station-name match. Confirmed older logos with a recorded end date were excluded. Availability varies by station and country.

Stations with the same artwork use one WebP in the APK and one decoded image in the launcher cache. For example, US stations KNWQ and KNWZ share the K-NEWS tile that shows both frequencies. Separate local or frequency-specific designs keep their own file.

The APK contains 160 × 160 WebP tiles. Source images were cropped to visible bounds, resized and padded for display. Each image retains the license or public-domain designation recorded for its source. The artwork credit table contains the image ID, filename, credited creator, license, license URL, source file page, WebP SHA-256 and station QIDs. The build checks all image hashes before packaging. Broadcaster trademarks belong to their respective owners. [Individual credits](../src/main/assets/artwork.tsv) · [Commons reuse guidance](https://commons.wikimedia.org/wiki/Commons:Reusing_content_outside_Wikimedia)

Los nombres, países e indicativos internacionales proceden de Wikidata. Las fichas identifican emisoras de distintas bandas, ediciones regionales y algunos nombres históricos. Para resolver nombres repetidos, selecciona el país en el directorio. La recepción local y las frecuencias las comunica el sintonizador. En la tabla de cobertura, la primera cifra cuenta fichas y la segunda cuenta las que llevan un logo incluido en el APK. Varias fichas pueden compartir imagen. [Cobertura](coverage.tsv)

Las emisoras que tienen el mismo logo comparten un WebP en el APK y una imagen en la caché del launcher. Por ejemplo, KNWQ y KNWZ comparten el logo de K-NEWS que lleva las dos frecuencias. Las variantes con un nombre local o una frecuencia propia conservan su diseño.

Los WebP de 160 × 160 píxeles se recortaron, redimensionaron y centraron. Cada archivo conserva la licencia o designación de dominio público de su fuente. Puedes consultar autor, licencia y origen desde el icono de información de la ficha. [Créditos por archivo](../src/main/assets/artwork.tsv)

### FM programme identification

The selected station country also scopes PI matching. When all countries are shown, the unit’s system region is used for PI lookup. Changing DialLane’s display language leaves the system region alone. The APK contains 39 documented Spanish PI codes and 8,506 US assignments generated from licensed FCC call letters. US rows were matched by facility ID to Wikidata and checked against NRSC allocations, excluding ambiguous codes and translator conflicts. British PI recognition covers 53 codes and on-air names matched to Ofcom VHF data. Other European entries use station names, aliases and on-air artwork. [US assignments](../src/main/assets/rbds.tsv) · [FCC facility snapshot](https://enterpriseefiling.fcc.gov/dataentry/api/download/dbfile/11-26-2026/facility.zip) · [NRSC-4-B, Annex D](https://www.nrscstandards.org/standards-and-guidelines/documents/archive/nrsc-4-b-standard-2005.pdf) · [NRSC full-service assignments](https://picodes.nrscstandards.org/fs_pi_codes_allocated.html)

El país elegido limita la identificación por PI. Con «Todos los países» se utiliza la región del sistema de la radio. La identificación por PI cuenta con 39 códigos en España, 53 en Reino Unido y 8.506 en Estados Unidos. También se reconocen nombres y alias emitidos por el sintonizador.

UK PI and programme service names contain public sector information from Ofcom licensed under the Open Government Licence v3.0. The 53 matches were stable in three VHF transmitter snapshots and excluded ambiguous or switched identifiers. The four national BBC services also recognize the short PS spelling BBC R1–R4.
[Ofcom technical parameters](https://www.ofcom.org.uk/tv-radio-and-on-demand/coverage-and-transmitters/radio-tech-parameters) · [October 2026 source snapshot](https://web.archive.org/web/20261015084753id_/https://www.ofcom.org.uk/siteassets/resources/documents/spectrum/tv-transmitter-guidance/tech-parameters/txparamsvhf.csv?v=423472) · [Open Government Licence](https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/) · [UK assignments](../src/main/assets/rds-gb.tsv)

To contribute a missing image, include the station name, country, callsign or Wikidata QID, and an image source showing its reuse terms. For a correction, identify the existing catalog entry and the replacement file.

Para aportar un logo que falta, indica el nombre, el país y el indicativo o QID de la emisora. Añade una fuente de la imagen con sus condiciones de reutilización. Para corregir un logo, identifica la ficha y el archivo de reemplazo.
