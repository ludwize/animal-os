package com.ludwize.animalcare.ui

import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.AnimalStatus
import com.ludwize.animalcare.data.AppLang
import com.ludwize.animalcare.data.AppMode
import com.ludwize.animalcare.data.CaseEvent
import com.ludwize.animalcare.data.CaseFile
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.HealthEntry
import com.ludwize.animalcare.data.HealthType
import com.ludwize.animalcare.data.Origin
import com.ludwize.animalcare.data.Prefs
import com.ludwize.animalcare.data.Reminder
import com.ludwize.animalcare.data.Repeat
import com.ludwize.animalcare.data.Sex
import com.ludwize.animalcare.data.Species
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.data.Treatment
import com.ludwize.animalcare.data.tr

/**
 * Made-up data in the chosen UI language, for the how-to page screenshots on sharo.kravos.net.
 * Branch claude/guide-shots only (never merged), emulator only. Same animals and entries as the store shots.
 */
object DemoShots {
    fun seedIfEmpty(lang: AppLang) {
        if (Store.db.value.animals.isNotEmpty()) return
        Prefs.lang = lang
        Prefs.currency = "EUR"
        Prefs.introDone = true
        Prefs.onboarded = true
        Prefs.setMode(AppMode.OWNER)
        val t = Dates.today()
        val now = System.currentTimeMillis()
        val vet = tr("Veterinarska ambulanta Zelena", "Greenfield Vet Clinic", "Clínica Veterinaria Arboleda", "Clinica Veterinaria Il Prato", "Clinique vétérinaire Les Prés")
        val weigh = tr("Merenje", "Weigh-in", "Pesaje", "Pesata", "Pesée")

        val max = Animal(
            name = "Max", species = Species.DOG, breed = tr("Mešanac labradora", "Labrador mix", "Mestizo de labrador", "Meticcio labrador", "Croisé labrador"),
            sex = Sex.MALE, neutered = true, birthDay = t - 365 * 5 - 70,
            color = tr("Crn", "Black", "Negro", "Nero", "Noir"), chip = "999000000000001",
            status = AnimalStatus.HOME, origin = Origin.ADOPTED, originDay = t - 365 * 4,
            originPlace = tr("Udruženje Srećni repovi", "Happy Tails Rescue", "Protectora Colas Felices", "Associazione Code Felici", "Association Queues Heureuses"),
            notes = tr("Voli duge šetnje i teniske loptice. Plaši se petardi.", "Loves long walks and tennis balls. Scared of fireworks.",
                "Le encantan los paseos largos y las pelotas de tenis. Le asustan los petardos.",
                "Adora le lunghe passeggiate e le palline da tennis. Ha paura dei botti.",
                "Adore les longues promenades et les balles de tennis. A peur des pétards."),
        )
        Store.saveAnimal(max)
        listOf(31.8 to 330L, 31.2 to 240L, 30.6 to 150L, 30.1 to 60L, 29.7 to 4L).forEach { (kg, ago) ->
            Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.WEIGHT, day = t - ago, title = weigh, weightKg = kg))
        }
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.VACCINE, day = t - 352, title = tr("Besnilo", "Rabies", "Rabia", "Rabbia", "Rage"), vet = vet, nextDueDay = t + 13, cost = 35.0))
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.VACCINE, day = t - 120, title = tr("DHPP revakcinacija", "DHPP booster", "Refuerzo DHPP", "Richiamo DHPP", "Rappel DHPP"), vet = vet, nextDueDay = t + 245, cost = 40.0))
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.DEWORM, day = t - 25, title = tr("Tableta protiv buva i krpelja", "Flea and tick tablet", "Pastilla antipulgas y garrapatas", "Compressa contro pulci e zecche", "Comprimé anti-puces et tiques"), nextDueDay = t + 5))
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.CHECKUP, day = t - 18, title = tr("Pregled uha", "Ear check", "Revisión del oído", "Controllo orecchio", "Contrôle de l'oreille"), vet = vet,
            notes = tr("Blaga upala uha, kapi 10 dana.", "Mild ear infection, drops for 10 days.", "Otitis leve, gotas durante 10 días.", "Lieve otite, gocce per 10 giorni.", "Légère otite, gouttes pendant 10 jours."), cost = 45.0))
        Store.saveHealth(HealthEntry(animalId = max.id, type = HealthType.LAB, day = t - 18, title = tr("Bris uha", "Ear swab", "Frotis de oído", "Tampone auricolare", "Prélèvement auriculaire"), vet = vet,
            notes = tr("Gljivice, bez bakterija.", "Yeast, no bacteria.", "Levaduras, sin bacterias.", "Lieviti, nessun batterio.", "Levures, pas de bactéries.")))
        Store.saveTreatment(Treatment(animalId = max.id, name = tr("Kapi za uši", "Ear drops", "Gotas para los oídos", "Gocce auricolari", "Gouttes auriculaires"),
            dose = tr("4 kapi, levo uho", "4 drops, left ear", "4 gotas, oído izquierdo", "4 gocce, orecchio sinistro", "4 gouttes, oreille gauche"),
            times = listOf(8 * 60, 20 * 60), startDay = t - 3, endDay = t + 7))
        Store.saveReminder(Reminder(animalId = max.id, title = tr("Kupi hranu za psa (Max)", "Buy dog food (Max)", "Comprar comida para perro (Max)", "Comprare cibo per cani (Max)", "Acheter des croquettes (Max)"), at = Dates.millisOf(t + 1, 17 * 60)))

        val luna = Animal(
            name = "Luna", species = Species.CAT, breed = tr("Tigrasta", "Tabby", "Atigrada", "Tigrata", "Tigrée"), sex = Sex.FEMALE, neutered = true,
            birthDay = t - 365 * 3 - 10, color = tr("Siva tigrasta", "Grey tabby", "Atigrada gris", "Tigrata grigia", "Tigrée grise"), chip = "999000000000002",
            status = AnimalStatus.HOME, origin = Origin.FOUND, originDay = t - 365 * 3 + 60,
        )
        Store.saveAnimal(luna)
        Store.saveHealth(HealthEntry(animalId = luna.id, type = HealthType.VACCINE, day = t - 200, title = tr("Vakcina protiv mačjeg kijavca", "Cat flu vaccine", "Vacuna contra la gripe felina", "Vaccino contro l'influenza felina", "Vaccin contre le coryza"), vet = vet, nextDueDay = t + 165, cost = 30.0))
        Store.saveHealth(HealthEntry(animalId = luna.id, type = HealthType.WEIGHT, day = t - 30, title = weigh, weightKg = 4.3))
        Store.saveReminder(Reminder(animalId = luna.id, title = tr("Zaštita od parazita (Luna)", "Deworming (Luna)", "Desparasitación (Luna)", "Sverminazione (Luna)", "Vermifuge (Luna)"), at = Dates.millisOf(t + 9, 9 * 60), repeat = Repeat.MONTHLY))

        val bella = Animal(
            name = "Bella", species = Species.DOG, breed = tr("Bigl", "Beagle", "Beagle", "Beagle", "Beagle"), sex = Sex.FEMALE, neutered = false,
            birthDay = t - 300, color = tr("Trobojna", "Tricolour", "Tricolor", "Tricolore", "Tricolore"), status = AnimalStatus.HOME, origin = Origin.BOUGHT, originDay = t - 220,
        )
        Store.saveAnimal(bella)
        Store.saveHealth(HealthEntry(animalId = bella.id, type = HealthType.VACCINE, day = t - 200, title = tr("Vakcine za štene", "Puppy vaccines", "Vacunas de cachorro", "Vaccini del cucciolo", "Vaccins du chiot"), vet = vet, nextDueDay = t + 30))

        val pip = Animal(
            name = "Pip", species = Species.HEDGEHOG, sex = Sex.UNKNOWN, status = AnimalStatus.IN_CARE,
            origin = Origin.RESCUED, originDay = t - 6, originPlace = tr("Pronađen pored puta", "Found by the road", "Encontrado junto a la carretera", "Trovato lungo la strada", "Trouvé au bord de la route"),
        )
        Store.saveAnimal(pip)
        Store.saveCase(
            CaseFile(
                animalId = pip.id, title = caseTitle(), openedDay = t - 6,
                reason = tr("Pronađen kako hramlje pored puta", "Found limping by the road", "Encontrado cojeando junto a la carretera", "Trovato zoppicante lungo la strada", "Trouvé en train de boiter au bord de la route"),
                place = tr("Staza pored reke", "Riverside path", "Camino junto al río", "Sentiero lungo il fiume", "Chemin au bord de la rivière"),
                events = listOf(
                    CaseEvent(at = now - 6 * 86_400_000L, text = tr("Prijem, rana očišćena", "Intake, wound cleaned", "Llegada, herida limpiada", "Arrivo, ferita pulita", "Arrivée, plaie nettoyée")),
                    CaseEvent(at = now - 4 * 86_400_000L, text = tr("Kod veterinara, nema preloma", "Vet check, no fracture", "Revisión veterinaria, sin fractura", "Visita veterinaria, nessuna frattura", "Visite vétérinaire, pas de fracture")),
                    CaseEvent(at = now - 2 * 86_400_000L, text = tr("Jede sam, rana zarasta", "Eating on its own, wound healing", "Come solo, la herida cicatriza", "Mangia da solo, la ferita guarisce", "Mange seul, la plaie cicatrise")),
                ),
            ),
        )
        Store.saveReminder(Reminder(animalId = pip.id, title = tr("Promeni zavoj (Pip)", "Change bandage (Pip)", "Cambiar vendaje (Pip)", "Cambiare la fasciatura (Pip)", "Changer le pansement (Pip)"), at = Dates.millisOf(t + 1, 10 * 60), repeat = Repeat.DAILY))
        val kitten = Animal(name = "Oscar", species = Species.CAT, status = AnimalStatus.FOR_ADOPTION, origin = Origin.FOUND, originDay = t - 40)
        Store.saveAnimal(kitten)
        Store.saveCase(CaseFile(animalId = kitten.id, title = tr("Pronađeno mače", "Found kitten", "Gatito encontrado", "Gattino trovato", "Chaton trouvé"), openedDay = t - 40,
            reason = tr("Pronađeno samo u parku", "Found alone in a park", "Encontrado solo en un parque", "Trovato da solo in un parco", "Trouvé seul dans un parc"),
            place = tr("Gradski park", "City park", "Parque municipal", "Parco cittadino", "Parc municipal")))
    }

    fun caseTitle() = tr("Povređena noga", "Injured leg", "Pata herida", "Zampa ferita", "Patte blessée")
}
