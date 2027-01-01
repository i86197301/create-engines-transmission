"""Makes the guide book: its texts (they go into the language files), the order of its chapters, its pictures, item and recipe.
Run it from anywhere: py tools/guide.py. It can be run again and again."""
import json
import os
import random
import struct
import sys
import zlib

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_0_4_0 import A, MOD, dump, recipe, write  # noqa: E402

KEY = MOD + '.guide.'


def head(uk, en):
    return 'head', uk, en


def text(uk, en):
    return 'text', uk, en


def items(*ids):
    return 'items', [i if ':' in i else f'{MOD}:{i}' for i in ids]


def made(id):
    """How it is made: the recipe is taken from the game itself, so it is always the right one."""
    return 'recipe', id if ':' in id else f'{MOD}:{id}'


# id, icon, names, what is in it.
CHAPTERS = [
    ('start', 'guide_book', 'З чого почати', 'Where to begin', [
        text('Цей мод додає справжні дизельні двигуни, генератори й усе, що треба, щоб зібрати тролейбус.',
             'This mod adds real diesel engines, generators and everything you need to build a trolleybus.'),
        head('Перший двигун', 'The first engine'),
        text('1. Збери малий двигун, наприклад I4, і залий у нього дизель.', '1. Make a small engine, for example an I4, and fill it with diesel.'),
        text('2. Постав акумулятор і замок запалювання.', '2. Place an accumulator and an ignition lock.'),
        text('3. З\'єднай їх дротами з Create: Electroenergetics.', '3. Join them with wires of Create: Electroenergetics.'),
        text('4. Встав ключ, поверни на «Вкл» і затримай на «Пуск».', '4. Put the key in, turn it to On and hold it at Start.'),
        items('i4_engine', 'small_accumulator_48v', 'ignition_lock', 'ignition_key'),
        head('Окуляри інженера', 'Engineer\'s goggles'),
        text('Надінь окуляри Create й глянь на двигун, ротор чи намагнічувач: побачиш оберти, потужність і чого бракує.',
             'Put on the goggles of Create and look at an engine, a rotor or a magnetizer: you will see its speed, its power and what it lacks.'),
        items('create:goggles', 'create:wrench'),
        text('Ключ Create знімає те, що стоїть на двигуні, столі чи валу.', 'The wrench of Create takes off whatever was put on an engine, a desk or a shaft.'),
    ]),
    ('engines', 'v8_engine', 'Двигуни', 'Engines', [
        text('Літера це форма, число це скільки циліндрів. Більше циліндрів, більше сили.',
             'The letter is the shape, the number is how many cylinders there are. More cylinders give more power.'),
        text('I: рядний, вузький і довгий. V: два ряди. W: чотири ряди, найкоротший. B: опозитний, найнижчий.',
             'I: inline, narrow and long. V: two banks. W: four banks, the shortest. B: boxer, the lowest.'),
        items('i4_engine', 'v8_engine', 'w12_engine', 'b4_engine'),
        head('Три розміри', 'Three sizes'),
        text('Малі: до 256 об/хв.', 'Small: up to 256 RPM.'),
        text('Локомотивні: до 160 об/хв, у 4 рази сильніші за малі.', 'Locomotive: up to 160 RPM, 4 times as strong as the small ones.'),
        items('big_i6_engine', 'big_v12_engine', 'big_w16_engine', 'big_b8_engine'),
        text('Промислові: до 96 об/хв, у 16 разів сильніші за малі. Займають 3 на 3 блоки.',
             'Industrial: up to 96 RPM, 16 times as strong as the small ones. They take 3 by 3 blocks.'),
        items('industrial_i6_engine', 'industrial_v12_engine', 'industrial_v20_engine'),
        head('Паливо', 'Fuel'),
        text('Годиться паливо з Diesel Generators і з Petrochem: дизель, бензин, гас, мазут. Лий відром або підведи трубу з будь-якого боку.',
             'Fuel of Diesel Generators and of Petrochem will do: diesel, gasoline, kerosene, fuel oil. Use a bucket, or a pipe on any side.'),
        head('Кілька разом', 'Several together'),
        text('Клацни двигуном по торцю вала іншого: вони стануть одним, і потужність додасться. Локомотивні можна ставити й упритул бік до боку.',
             'Click the shaft end of an engine with another one: they become one and their power adds up. Locomotive engines can also stand side by side.'),
        made('i4_engine'),
    ]),
    ('ignition', 'ignition_lock', 'Запуск двигуна', 'Starting an engine', [
        text('Двигун заводить електричний стартер. Йому треба від 18 В і паливо в баку.',
             'An electric starter starts the engine. It needs at least 18 V, and fuel in the tank.'),
        head('Клеми двигуна', 'Terminals of the engine'),
        text('30: плюс акумулятора.', '30: plus of the accumulator.'),
        text('31: мінус акумулятора.', '31: minus of the accumulator.'),
        text('15: запалювання, від контакту 15 замка.', '15: ignition, from contact 15 of the lock.'),
        text('50: стартер, від контакту 50 замка.', '50: starter, from contact 50 of the lock.'),
        text('W: сигнал обертів для тахометра.', 'W: speed signal for a tachometer.'),
        text('На контакт 30 замка теж веди плюс акумулятора.', 'Contact 30 of the lock gets the plus of the accumulator too.'),
        head('Замок і ключ', 'Lock and key'),
        text('ПКМ ключем: вставити. ПКМ: на крок далі, Викл, ACC, Вкл. Утримуй на «Вкл»: пуск. Shift + ПКМ порожньою рукою: на крок назад, а з «Викл» вийняти ключ.',
             'Right-click with the key: put it in. Right-click: one step on, Off, ACC, On. Hold at On: start. Shift + right-click with an empty hand: one step back, and from Off it takes the key out.'),
        text('Замок стає на стіл, на локомотивний дизель або окремим блоком.', 'The lock goes on a desk, on a locomotive diesel or stands as a block of its own.'),
        made('ignition_lock'),
        made('ignition_key'),
        text('Якщо вимкнути запалювання або зняти живлення, двигун заглухне.', 'Without ignition or power the engine stops.'),
    ]),
    ('turbines', 'turbine_mk3', 'Турбіни', 'Turbines', [
        text('Турбіна додає двигуну сили. Оберти лишаються такі самі. Ставиться на будь-який двигун: малий, локомотивний чи промисловий.',
             'A turbine makes an engine stronger. The speed stays the same. It fits any engine: small, locomotive or industrial.'),
        text('Mk. I: одна турбіна, +12,5% сили, +5% палива.', 'Mk. I: one turbine, +12.5% power, +5% fuel.'),
        text('Mk. II: дві турбіни, +25% сили, +10% палива.', 'Mk. II: two turbines, +25% power, +10% fuel.'),
        text('Mk. III: чотири турбіни, +50% сили, +20% палива.', 'Mk. III: four turbines, +50% power, +20% fuel.'),
        items('turbine_mk1', 'turbine_mk2', 'turbine_mk3'),
        text('ПКМ турбіною по двигуну: стане на місце. Інша марка замінить стару, а стара повернеться. Ключем: зняти.',
             'Right-click an engine with a turbine to put it in. Another grade takes the place of the old one, which comes back to you. A wrench takes it off.'),
        text('Це пласкі вентилятори з ґратами, як на даху тепловоза. Вони лежать зверху на двигуні й крутяться разом із ним. Місця довкола не треба.', 'They are flat fans under a grille, like those on the roof of a diesel locomotive. They lie on top of the engine and turn with it. They need no room around it.'),
        made('turbine_mk1'),
        made('turbine_mk2'),
        made('turbine_mk3'),
    ]),
    ('reducer', 'rotation_reducer', 'Редуктор', 'The reducer', [
        text('1 оберт Create це 60 обертів мода. Перетворює їх лише редуктор, і межі в 256 об/хв за ним немає.',
             '1 turn of Create is 60 turns of this mod. Only the reducer changes one into the other, and behind it there is no limit of 256 RPM.'),
        text('Ззаду до нього йде двигун або вал Create. Спереду: генератор, ротор або вали до них.',
             'An engine or a shaft of Create goes to its back. In front: a generator, a rotor or shafts to them.'),
        text('Працює в обидва боки: може й крутити механізми Create.', 'It works both ways: it can turn machines of Create too.'),
        text('Двигун на 256 об/хв дає за редуктором 15 360 об/хв, на 160 дає 9600, на 96 дає 5760.',
             'Behind a reducer an engine with 256 RPM gives 15,360 RPM, one with 160 gives 9600, one with 96 gives 5760.'),
        made('rotation_reducer'),
    ]),
    ('generator', 'generator', 'Блок генератора', 'Generator block', [
        text('Найпростіше джерело струму. Постав його впритул до редуктора або на вал від нього. За ним можна ставити наступні.',
             'The simplest source of current. Place it right at a reducer or on a shaft from it. More of them can follow behind.'),
        text('Без покращень дає 8 кВт на 7680 об/хв. Удвічі швидше: удвічі більше.', 'As it is it gives 8 kW at 7680 RPM. Twice as fast is twice as much.'),
        head('Покращення', 'Upgrades'),
        text('ПКМ магнітами однієї марки: треба 8 одразу.', 'Right-click with magnets of one grade: 8 are needed at once.'),
        text('ПКМ мідним дротом: до 8 штук.', 'Right-click with copper wire: up to 8 of them.'),
        text('З 8 магнітами Mk. III і 8 дротами виходить 250 кВт на тих самих обертах.', 'With 8 magnets Mk. III and 8 wires it gives 250 kW at the same speed.'),
        text('ПКМ порожньою рукою: змінити напругу.', 'Right-click with an empty hand: change the voltage.'),
        made('generator'),
    ]),
    ('structure', 'create:shaft', 'Ротор і статор', 'Rotor and stator', [
        text('Збирається з валів Create й дає набагато більше за блок. Ротор крутиться, статор стоїть.',
             'It is built from shafts of Create and gives far more than the block. The rotor turns, the stator stands still.'),
        head('Ротор', 'Rotor'),
        text('Проклади вали від редуктора й клацай по них магнітами: до 8 на кожен вал. Рівні можна змішувати.', 'Lay shafts from the reducer and click them with magnets: up to 8 on every shaft. Grades can be mixed.'),
        text('Кожен магніт додає за оберт на хвилину: Mk. I 0,05 В, Mk. II 0,16 В, Mk. III 0,5 В. Вісім Mk. III дають 4 В.',
             'Each magnet adds for every RPM: Mk. I 0.05 V, Mk. II 0.16 V, Mk. III 0.5 V. Eight Mk. III give 4 V.'),
        items('create:shaft', 'magnet_mk1', 'magnet_mk2', 'magnet_mk3'),
        head('Статор', 'Stator'),
        text('Постав два нерухомі вали торцями до ротора, на одній прямій уздовж нього. ПКМ мідним дротом по першому, потім по другому: між ними ляже котушка.',
             'Place two shafts that do not turn, with their ends to the rotor and in one line along it. Right-click the first with copper wire, then the second: a coil goes between them.'),
        text('Кожен наступний дріт по котушці робить її товщою. На 2 блоки довжини влазить 8 дротів, на кожен наступний блок ще 4.',
             'Every further wire on the coil makes it thicker. 8 wires fit on 2 blocks, and 4 more on every next block.'),
        text('Кожен дріт дає 0,1 А на блок довжини котушки.', 'Every wire gives 0.1 A for each block that the coil is long.'),
        text('Навколо ротора стає до 8 котушок: чотири з боків і чотири по кутах. Для кутів є похилий вал: клацни ним по ротору.',
             'Up to 8 coils fit around a rotor: four at its sides and four at the corners. For the corners there is a tilted shaft: click the rotor with it.'),
        made('tilted_shaft'),
        head('Зняти струм', 'Taking the current'),
        text('Постав на вал ротора Alternator Brushes з Electroenergetics і веди дроти від них. Без щіток струму немає.',
             'Put Alternator Brushes of Electroenergetics on the shaft of the rotor and run wires from them. Without brushes there is no current.'),
        items('electroenergetics:alternator_brushes'),
    ]),
    ('magnets', 'magnet_mk3', 'Магніти', 'Magnets', [
        text('Mk. I робиться зі звичайних магнітів Electroenergetics. Для Mk. II і Mk. III треба магніт попереднього рівня, 2 блоки зарядженого сплаву і 2 незаряджені злитки: виходить 2 магніти.',
             'Mk. I is made of ordinary magnets of Electroenergetics. Mk. II and Mk. III need a magnet of the grade before, 2 blocks of a charged alloy and 2 uncharged ingots of it: that makes 2 magnets.'),
        made('magnet_mk1'),
        head('Mk. II', 'Mk. II'),
        text('Залізно-золотий сплав: залізо, золото й мідь у міксері з підігрівом.', 'Iron-gold alloy: iron, gold and copper in a heated mixer.'),
        made('iron_gold_ingot'),
        made('charged_iron_gold_block'),
        made('magnet_mk2'),
        head('Mk. III', 'Mk. III'),
        text('Незеритово-діамантовий сплав: незерит, 2 золота й 2 діаманти в міксері із суперпідігрівом. Виходить 3 злитки.', 'Netherite-diamond alloy: netherite, 2 gold and 2 diamonds in a superheated mixer. That makes 3 ingots.'),
        made('netherite_diamond_ingot'),
        made('charged_netherite_diamond_block'),
        made('magnet_mk3'),
        text('Злитки для блоків перед тим треба зарядити. Як саме, написано в наступному розділі.', 'The ingots for the blocks have to be charged first. The next chapter tells how.'),
    ]),
    ('magnetizer', 'impulse_magnetizer', 'Намагнічувач', 'Magnetizer', [
        text('Заряджає злитки сплавів одним сильним імпульсом. Клацни ним по депо або стрічці: стане на 2 блоки вище, як прес.',
             'It charges alloy ingots with one strong impulse. Click a depot or a belt with it: it goes 2 blocks above, like a press.'),
        head('Живлення', 'Power'),
        text('З\'єднай два контакти зверху двома дротами з високовольтним конденсатором Electroenergetics і заряди його. Полярність будь-яка.',
             'Join the two contacts on its top to a high voltage capacitor of Electroenergetics with two wires, and charge that one. Either polarity will do.'),
        text('Енергія дорівнює ½·C·V²: удвічі вища напруга дає вчетверо більше. Кілька конденсаторів паралельно складають свій заряд.',
             'The energy is ½·C·V²: twice the voltage gives four times as much. Several capacitors in parallel add up.'),
        text('Коли заряду вистачає, імпульс буде сам.', 'As soon as there is enough charge it fires by itself.'),
        text('Залізно-золотий злиток бере 20 кДж, незеритово-діамантовий 200 кДж.', 'An iron-gold ingot takes 20 kJ, a netherite-diamond one 200 kJ.'),
        made('charged_iron_gold_ingot'),
        made('charged_netherite_diamond_ingot'),
        made('impulse_magnetizer'),
    ]),
    ('wires', 'power_wire_spool', 'Дроти й троси', 'Wires and cables', [
        text('Дроти беруться з Electroenergetics. Силовий дріт цього мода товстий і голий, він для великих струмів і для контактної мережі.',
             'Wires come from Electroenergetics. The power wire of this mod is thick and bare, for high currents and for the overhead line.'),
        text('Shift + ПКМ по блоку: закріпити дріт рівно там, куди дивишся, і вести далі. Shift + ПКМ у повітря: скасувати.',
             'Shift + right-click a block: fix the wire exactly where you look and lead it on. Shift + right-click the air: cancel.'),
        text('Затисни Ctrl із дротом у руці: видно, де дроти вже закріплено, і туди можна причепитися знову.',
             'Hold Ctrl with a wire in your hand to see where wires are fixed already, and to fix one there again.'),
        made('power_wire_spool'),
        head('Щоб не провисав', 'So that it does not sag'),
        text('Натягувач: один на кожні 4 блоки дроту. З Ctrl клацни один раз, і вся лінія візьме, скільки їй треба.',
             'Wire tensioner: one for every 4 blocks of wire. Click once with Ctrl and the whole line takes what it needs.'),
        made('wire_tensioner'),
        head('Трос керування', 'Control cable'),
        text('Це не дріт, а механічний трос. Він веде газ від стола до двигуна й поворот від керма до коліс.',
             'This is no wire but a mechanical cable. It carries the throttle from a desk to an engine, and the steering from the wheel to the wheel mounts.'),
        made('throttle_cable_spool'),
    ]),
    ('desk', 'desk', 'Стіл керування', 'Control desk', [
        text('Клацни приладом по панелі: він стане там, куди дивишся. Зелений контур: можна, червоний: ні. Ключем: зняти. Клік по вільному місцю відкриває вікно столу.',
             'Click the panel with an instrument: it goes where you look. A green outline means yes, a red one no. A wrench takes it off. A click on a free place opens the window of the desk.'),
        text('Контакти приладів під панеллю, біля свого приладу. З дротом або тросом у руці панель стає прозорою.',
             'The contacts are under the panel, by their own instrument. With a wire or a cable in your hand the panel becomes transparent.'),
        text('Столи поруч працюють як один.', 'Desks side by side work as one.'),
        made('desk'),
        head('Газ', 'Throttle'),
        text('Ручка газу або педаль і трос керування від неї до двигуна. Без троса двигун працює на повних обертах.',
             'A throttle lever or a pedal, and a control cable from it to the engine. Without a cable the engine runs at full speed.'),
        items('throttle_lever', 'gas_pedal', 'brake_pedal', 'parking_brake'),
        head('Прилади', 'Instruments'),
        text('Тахометр: плюс від контакту 15, 31 це мінус, W від двигуна. Амперметр і вольтметр беруться з Electroenergetics, датчик швидкості з Create Aeronautics.',
             'Tachometer: plus from contact 15, 31 is minus, W from the engine. The ammeter and the voltmeter come from Electroenergetics, the velocity sensor from Create Aeronautics.'),
        items('tachometer', 'electroenergetics:ammeter', 'electroenergetics:voltmeter', 'simulated:velocity_sensor'),
    ]),
    ('wheels', 'steered_wheel_mount', 'Колеса й кермо', 'Steering', [
        text('Для цього розділу треба Create Aeronautics.', 'This chapter needs Create Aeronautics.'),
        text('Керовані кріплення повертають за кермом, якщо до них іде трос керування: від вушка під кермом до першого, далі від кріплення до кріплення.',
             'Steered mounts follow the steering wheel if a control cable goes to them: from the eye under the wheel to the first one, then from mount to mount.'),
        text('ПКМ порожньою рукою по боці кріплення: в який бік воно повертає.', 'Right-click the side of a mount with an empty hand: which way it turns.'),
        items('steering_wheel', 'steered_wheel_mount', 'double_wheel_mount', 'steered_double_wheel_mount'),
        made('steering_wheel'),
        head('Крісло водія', 'Driver\'s seat'),
        text('Став його перед столом, не далі 4 блоків. W газ, S гальмо, A і D кермо, Shift встати.',
             'Place it before a desk, at most 4 blocks away. W is the throttle, S the brake, A and D steer, Shift gets you up.'),
        made('driver_seat'),
    ]),
    ('traction', 'motor_wheel_mount', 'Електрична тяга', 'Electric traction', [
        text('Кріплення з мотором везе саме, без валів. Йому треба два дроти й від 80 В.', 'A mount with a motor drives by itself, without shafts. It needs two wires and at least 80 V.'),
        items('motor_wheel_mount', 'steered_motor_wheel_mount', 'double_motor_wheel_mount'),
        text('Важіль тяги на столі: + і − це живлення, М1 і М2 йдуть до моторів. 50% від 600 В це 300 В.',
             'The traction lever on a desk: + and − are the supply, M1 and M2 go to the motors. 50% of 600 V is 300 V.'),
        text('Важіль це Throttle Lever з Aeronautics, а без неї Analog Lever з Create.', 'The lever is the Throttle Lever of Aeronautics or, without that, the Analog Lever of Create.'),
        items('simulated:throttle_lever', 'create:analog_lever', 'reverser', 'reverser_key'),
        text('Реверс: вперед, 0, назад. Без ключа або на 0 машина стоїть.', 'Reverser: forwards, 0, back. Without its key or at 0 the vehicle stays put.'),
        text('З педаллю газу струм іде, лише поки вона натиснута.', 'With a throttle pedal the current flows only while it is pressed.'),
        made('reverser'),
    ]),
    ('line', 'line_support', 'Контактна мережа', 'Overhead line', [
        text('Опора тримає два дроти: плюс і мінус. Клацни нею по боці стовпа, і кронштейн сам дістане до нього.',
             'A support holds two wires: plus and minus. Click the side of a post with it and its arm reaches the post by itself.'),
        text('Між опорами протягни силовий дріт. Рівним його роблять натягувачі, а зовсім рівним несучий трос: клацни опору, дріт, наступну опору.',
             'Run power wire between the supports. Tensioners make it straight, and a carrying cable quite straight: click a support, the wire, the next support.'),
        items('line_support', 'power_wire_spool', 'wire_tensioner', 'carrying_cable'),
        made('line_support'),
        head('Криві й перехрестя', 'Curves and crossings'),
        text('Криві бувають на 30°, 60° і 90°. Ключ міняє радіус, порожня рука бік. Що більший радіус, то швидше можна їхати.',
             'There are curves of 30°, 60° and 90°. A wrench changes the radius, an empty hand the side. The bigger the radius, the faster you may go.'),
        text('Посередині перехрестя струму немає: проїдь за інерцією.', 'There is no current in the middle of a crossing: roll through it.'),
        items('line_curve_30', 'line_curve_60', 'line_curve', 'line_crossing'),
        head('Стрілки', 'Switches'),
        text('Є на 20, 40, 60 і 80 км/год. Переводить редстоун або ручка стрілок на столі.', 'There are ones for 20, 40, 60 and 80 km/h. Redstone or the route selector on a desk throws them.'),
        items('line_switch', 'line_switch_40', 'line_switch_60', 'line_switch_80', 'route_selector'),
    ]),
    ('poles', 'trolley_base', 'Штанги', 'Trolley poles', [
        text('Постав штанги на дах. Вони беруть струм із двох дротів контактної мережі.', 'Put the poles on the roof. They take current from the two wires of the overhead line.'),
        made('trolley_base'),
        head('Мотузки', 'Ropes'),
        text('Клацни мотузкою по штанзі, потім по конектору Electroenergetics на тій самій машині, нижче за кінець штанги.',
             'Click a pole with a rope, then a connector of Electroenergetics on the same vehicle, lower than the end of the pole.'),
        text('ПКМ порожньою рукою по конектору: мотузка в руці. Погляд веде штангу вбік, коліщатко відпускає й підтягує. Ще раз ПКМ: закріпити.',
             'Right-click the connector with an empty hand: the rope is in your hand. Your look swings the pole, the mouse wheel lets it out and pulls it in. Right-click again: fix it.'),
        items('trolley_rope', 'pole_section', 'pole_section_2', 'pole_section_3', 'graphite_insert'),
        text('Секції подовжують штангу на 1, 2 або 3 блоки.', 'Sections make a pole 1, 2 or 3 blocks longer.'),
        text('Графітова вставка стирається об дріт. Стерта іскрить і гірше проводить: опусти штангу й заміни.',
             'The graphite insert wears off on the wire. A worn one sparks and conducts badly: lower the pole and change it.'),
        made('graphite_insert'),
    ]),
    ('doors', 'trolley_door', 'Двері', 'Doors', [
        text('Складаються вдвоє, двоє поруч відчиняються разом. Відчиняй рукою, редстоуном або напругою.',
             'They fold in two, and two side by side open together. Open them by hand, with redstone or with voltage.'),
        text('Контакти вгорі біля петель. Вимикач на столі тримає двері відчиненими, поки увімкнений. Кнопка Momentary Switch одним натиском відчиняє, другим зачиняє.',
             'The contacts are at the top by the hinges. A switch on a desk keeps the doors open while it is on. A Momentary Switch opens them with one press and closes them with the next.'),
        text('Працюють від 4 В. Від 12 В відчиняються за 4 секунди, від 48 В за секунду.', 'They work from 4 V. At 12 V they open in 4 seconds, at 48 V in one.'),
        items('trolley_door', 'electroenergetics:momentary_switch', 'electroenergetics:cut_off_switch'),
        made('trolley_door'),
    ]),
    ('storage', 'accumulator_96v', 'Акумулятори', 'Accumulators', [
        text('Є від 48 до 1536 В. Малі такі, як в Electroenergetics, два в одному блоці. Великі складаються в пару, високі ще місткіші.',
             'There are ones from 48 to 1536 V. The small ones are like those of Electroenergetics, two in a block. The big ones make pairs, the tall ones hold even more.'),
        items('small_accumulator_48v', 'small_accumulator_192v', 'accumulator_96v', 'tall_accumulator_96v', 'accumulator_768v'),
        text('Від 96 В кожен збирається з такого самого акумулятора попередньої напруги. Заряд при цьому пропадає.',
             'From 96 V on, each is made of the same kind of accumulator with the voltage before. Its charge is lost.'),
        made('small_accumulator_48v'),
        made('small_accumulator_96v'),
        head('Лічильники', 'Meters'),
        text('На 4, 5 і 6 полюсів. Входи зверху, виходи знизу. ПКМ відкриває вікно лічильника.', 'With 4, 5 and 6 poles. Inputs at the top, outputs below. Right-click opens the window of the meter.'),
        items('energy_meter_4p', 'energy_meter_5p', 'energy_meter_6p'),
    ]),
    ('trouble', 'create:wrench', 'Не працює?', 'Trouble?', [
        head('Двигун не заводиться', 'The engine does not start'),
        text('Перевір паливо, напругу від 18 В на 30 і 31, та чи йдуть 15 і 50 від замка.', 'Check the fuel, at least 18 V at 30 and 31, and whether 15 and 50 come from the lock.'),
        head('Двигун завжди на повних', 'The engine always runs at full speed'),
        text('Немає троса керування від ручки газу або педалі.', 'There is no control cable from a throttle lever or a pedal.'),
        head('Генератор не дає струму', 'The generator gives no current'),
        text('Його має крутити редуктор. На роторі мають бути магніти, поруч котушка, а на валу щітки. Статор стоїть нерухомо.',
             'A reducer has to turn it. The rotor needs magnets, a coil beside it and brushes on its shaft. The stator stands still.'),
        head('Намагнічувач мовчить', 'The magnetizer does nothing'),
        text('Обидва контакти мають іти до одного високовольтного конденсатора. Скільки заряду є й скільки треба, видно в окулярах.',
             'Both of its contacts have to go to the same high voltage capacitor. The goggles show the charge there is and the charge it needs.'),
        head('Машина не їде', 'The vehicle does not move'),
        text('Відпусти стоянкове гальмо, встав ключ у реверс, підніми важіль тяги й натисни газ.', 'Release the parking brake, put the key into the reverser, raise the traction lever and press the throttle.'),
        head('Бракує сили', 'Not enough power'),
        text('Постав турбіну, з\'єднай двигуни валами або візьми більший.', 'Put in a turbine, join engines by their shafts or take a bigger one.'),
    ]),
]

UI = {
    'title': ('Двигуни й трансмісія', 'Engines & Transmission'),
    'about': ('Клацни розділ. Коліщатко гортає, ПКМ вертає до змісту.', 'Click a chapter. The mouse wheel turns pages, right-click goes back here.'),
    'contents': ('Зміст', 'Contents'),
    'hint': ('ПКМ: відкрити. Як зібрати й під\'єднати все, що є в моді', 'Right-click: open. How to build and wire everything in the mod'),
}


def png(name, w, h, at):
    """at(x, y) gives r g b a."""
    rows = b''.join(b'\0' + b''.join(bytes(max(0, min(255, round(k))) for k in at(x, y)) for x in range(w)) for y in range(h))
    chunk = lambda kind, d: struct.pack('>I', len(d)) + kind + d + struct.pack('>I', zlib.crc32(kind + d))
    p = os.path.join(A, 'textures', *name.split('/')) + '.png'
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(rows, 9)) + chunk(b'IEND', b''))


W, H = 312, 208


def book(x, y):
    """The open book, 312 x 208; right of it, from 320, 0: a ribbon 12 x 26 and the same one under the mouse."""
    for u, light in ((320, 1), (336, 1.25)):
        if u <= x < u + 12 and y < 26:
            i = x - u
            if y >= 20 and abs(i - 5.5) < y - 19.5:
                return 0, 0, 0, 0
            k = light * (.7 if i in (0, 11) else 1.1 if i in (2, 3) else 1)
            return 158 * k, 44 * k, 38 * k, 255
    if x >= W or y >= H:
        return 0, 0, 0, 0
    grain = random.Random(x * 7919 + y * 104729).random()
    edge = min(x, y, W - 1 - x, H - 1 - y)
    if edge < 2 and min(x, W - 1 - x) + min(y, H - 1 - y) < 2:
        return 0, 0, 0, 0
    if edge < 6:
        # The cover, with brass at its corners.
        corner = min(x, W - 1 - x) + min(y, H - 1 - y) < 20
        k = (.55 if edge == 0 else 1.15 if edge == 1 else .7 if edge == 5 else 1) * (.96 + .08 * grain)
        r, g, b = (206, 160, 82) if corner else (52, 74, 78)
        return r * k, g * k, b * k, 255
    # Pages under the open ones, then the paper; it bends down to the middle.
    mid = min(abs(x - W / 2 + .5), 40)
    if edge < 9 and mid > 4:
        k = .8 if edge % 2 else .92
        return 222 * k, 206 * k, 172 * k, 255
    k = (1 - .45 * max(0, 1 - mid / 16) ** 2) * (.985 + .03 * grain)
    if mid < 1:
        k = .5
    return 240 * k, 227 * k, 198 * k, 255


ICON = [
    '................',
    '..dddddddddddd..',
    '.dBBccccccccBBd.',
    '.dBccccccccccBd.',
    '.dscccccccccccd.',
    '.dsccccgcgccccd.',
    '.dscccggggggccd.',
    '.dsccccghhgcccd.',
    '.dscccgghhggccd.',
    '.dsccccggggcccd.',
    '.dscccggcgggccd.',
    '.dscccccccccccd.',
    '.dBccccccccccBd.',
    '.dBBccccccccBBd.',
    '.dpppppppppppwd.',
    '..dddddddddddd..',
]
INK = {'.': (0, 0, 0, 0), 'd': (28, 40, 44, 255), 'c': (62, 90, 96, 255), 's': (44, 64, 70, 255), 'B': (206, 160, 82, 255), 'g': (226, 184, 100, 255),
       'h': (96, 66, 34, 255), 'p': (232, 218, 188, 255), 'w': (200, 184, 150, 255)}


def main():
    order, uk, en = [], {}, {}
    for id, icon, name_uk, name_en, blocks in CHAPTERS:
        uk[KEY + id], en[KEY + id] = name_uk, name_en
        out = []
        for i, b in enumerate(blocks):
            if b[0] in ('head', 'text'):
                key = f'{KEY}{id}.{i}'
                uk[key], en[key] = (s.replace('%', '%%') for s in b[1:])
                out.append({b[0]: key})
            else:
                out.append({b[0]: b[1]})
        order.append({'title': KEY + id, 'icon': icon if ':' in icon else f'{MOD}:{icon}', 'blocks': out})
    for k, (a, b) in UI.items():
        uk[KEY + 'ui.' + k], en[KEY + 'ui.' + k] = a, b
    uk[f'item.{MOD}.guide_book'], en[f'item.{MOD}.guide_book'] = 'Посібник «Двигуни й трансмісія»', 'Engines & Transmission Guide'
    dump(os.path.join(A, 'guide', 'book.json'), {'chapters': order})
    for code, names in (('uk_ua', uk), ('en_us', en)):
        p = os.path.join(A, 'lang', code + '.json')
        j = {k: v for k, v in json.load(open(p, encoding='utf8')).items() if not k.startswith(KEY)}
        j.update(names)
        write(p, json.dumps(j, ensure_ascii=False, indent=2) + '\n')
    png('gui/guide', 512, 256, book)
    png('item/guide_book', 16, 16, lambda x, y: INK[ICON[y][x]])
    dump(os.path.join(A, 'models', 'item', 'guide_book.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{MOD}:item/guide_book'}})
    recipe('guide_book', ['P', 'B'], {'P': '#c:plates/iron', 'B': 'minecraft:book'})
    print('guide done, chapters:', len(CHAPTERS))


if __name__ == '__main__':
    main()
