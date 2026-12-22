# Visual sources and placement

The adaptive launcher pairs an AI-illustrated ivory book, gilt edges, a ribbon and a four-point star with a burgundy radial gradient. The illustration is a 224 px WebP at xxxhdpi. The themed icon uses a separately drawn vector with gaps between the pages. Both marks fit within the 66 dp safe circle. The repository thumbnail and the 512 px store icon use the same composition.

The reference for 0.7.16 is the image of the tabernacle entrance in [何春勋《神吩咐造会幕（二）》](https://cclife.org/View/Article/9007), alongside the close-up supplied by the project owner. The wine-red fabric, incised gold posts, cool feet and tall folded border are an interpretation of the illustration. The geometry is original Compose drawing code. The app embeds no photographs or screenshots from the article.

The Bible library and edition covers carry the full cloth panel. The chapter grid and reading view use a thin woven edge beneath the heading. The lampstand remains on the Bible edition cover. The ten short marks on the two tablets are a small emblem on each Bible binding. The text pages do not repeat the emblem. The Quran collection uses a separate teal palette and geometric border.

The page background keeps its shading at the outer margins. Status icons, scripture text, verse numbers and playback highlights have clear backgrounds in both light and dark themes.

The earlier user-provided `sacred_gilded_line.png` came from `miniprogram/images/line.png`. The new panels and margins supersede it. The launcher still uses “Holy Scripture” and its localized equivalents.

## Android 0.7.19

The edition picker uses the palette and geometry of [Holy Books Web](https://github.com/leiyinghanguang/holybooks-web/tree/2a5531d98c845a6b692f468f658aed33da61fc38). The rosette follows the web edition’s SVG tile. A small repeatable grain provides the linen finish. Individual covers use the same binding colours and abbreviations as the website. The page heading and the top edge of each shelf share the same paired diamond ornament.

At widths of 760 dp and above, the two shelves sit side by side. The narrow layout stacks the collections. The theme button lives on the edition picker and applies across the app. On first use the app follows the system theme. Choosing the current system colour restores that behaviour.

## Android 0.7.21

The Bible index emblem draws on the vision in Zechariah 4:2–3 and 11–14. One golden lampstand with seven lights stands between two olive trees. The symmetrical branches, leaves, fruit and glow are original vector ornamentation. The composition is specific to the Bible index and is separate from the tabernacle entrance pictured on the shelves.

## Android 0.7.22

Two olive trees frame the entire Bible index. The trunks rise from the lower corners of the paper. The crowns spread across the burgundy cloth on either side of the seven lights. The narrow margins stay in place when the list scrolls, while the lampstand and crowns move with the title.

## Android 0.7.23

The trees extend beyond both sides of the Bible index. Only the inner branches appear on the burgundy cloth. A few leaf tips reach into the first 10 dp of each outer margin near the start of each testament. They scroll with the headings and book rows, leaving the rest of the list clear. The book rows have their original 12 dp phone margins and 18 dp tablet margins.

## Android 0.7.24

The Bible shelf in the Android edition picker pairs two textiles. The red and gold scrollwork behind its columns (`drawable-nodpi/bible_valance.jpg`) was generated from the project owner's tabernacle reference. Each narrow side curtain repeats one long-wing motif from the owner's selected cloth (`drawable-nodpi/bible_curtain.png`). Both are artistic interpretations. They scroll with the shelf. The olive branches and lampstand on the Bible index, the chapter selector and the Quran shelf keep their previous designs.

## Android 0.7.25

The Bible shelf retains its full-width horizontal trim, with a narrow curtain hanging from each end below the trim. Behind the columns, `WovenWings.kt` draws four small round motifs per vertical band. Each has four wings, blue and purple threads and an interlaced centre. The pattern is an artistic interpretation of the owner's close-up reference, inspired by Exodus 26 and Ezekiel 10. It replaces the floral textile from 0.7.24.

## Android 0.7.26

The Bible book list and chapter selector reuse the four-wing textile and narrow curtains from the edition shelf. The taller book banner has muted stitching behind its olive branches and seven lamps. Both lists draw the curtains on each scrolling row below the horizontal trim. The chapter hem ends above the story gallery so illustrations retain their full width.

## Android opening illustration

The owner’s close-up of the bronze altar inspired the lower viewpoint, upper bronze panels, diamond lattice below the waist, rings and utensils. The arrangement is an artistic interpretation of Exodus 27:1–8. `BronzeAltar.kt` draws the scene and the moving fire in Compose. The first run shows it while unpacking and indexing. Subsequent cold launches show a small version alongside the title only while the motto is visible. The illustration adds no network request, video asset or start-up delay.

## Android incense altar

The incense altar introduces Exodus 30:1 and Revelation 8:3–4. Its square top, four horns, gold moulding and two rings follow Exodus 30:1–6. The altar sits directly on the reading page. The smoke rises in its own layer, with a warm grey tint on light pages and a pale gold tint on dark pages. This ornament stays in the first verse's existing list item so audio, search results and parallel translations keep their verse positions.

## Android 0.8.6

The Bible chapter banner places the lampstand opposite the table of showbread, with the incense altar between them. The arrangement draws on Exodus 40:22–26. The table carries twelve loaves in two stacks of six, with a dish of frankincense on each stack. The 13 dp row scrolls with the book title. Only the seven flames and rising smoke move.
