import random
import time
from kivy.app import App
from kivy.uix.screenmanager import ScreenManager, Screen
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.gridlayout import GridLayout
from kivy.uix.button import Button
from kivy.uix.label import Label
from kivy.uix.popup import Popup
from kivy.clock import Clock
from kivy.core.window import Window
from kivy.uix.scrollview import ScrollView


class GateType:
    AND = "AND"
    OR = "OR"
    XOR = "XOR"
    NOT = "NOT"
    NAND = "NAND"
    NOR = "NOR"


class Difficulty:
    EASY = {"label": "سهل", "gates": 3, "inputs": 2, "time": 30}
    MEDIUM = {"label": "متوسط", "gates": 5, "inputs": 3, "time": 40}
    HARD = {"label": "صعب", "gates": 8, "inputs": 4, "time": 50}
    EXPERT = {"label": "خبير", "gates": 12, "inputs": 5, "time": 60}


class LogicCircuit:
    def __init__(self, diff):
        self.diff = diff
        self.nodes = {}
        self.switches = []
        self.output_node = None
        self.target = random.choice([True, False])
        self.moves = 0
        self._build()

    def _build(self):
        nid = 0
        for _ in range(self.diff["inputs"]):
            self.nodes[nid] = {"id": nid, "value": False, "is_input": True, "gate": None, "inputs": []}
            self.switches.append(nid)
            nid += 1

        gate_types = [GateType.AND, GateType.OR, GateType.XOR, GateType.NOT, GateType.NAND, GateType.NOR]
        for _ in range(self.diff["gates"]):
            gtype = random.choice(gate_types)
            available = list(range(nid))
            if gtype == GateType.NOT:
                inputs = [random.choice(available)]
            else:
                inputs = random.sample(available, min(2, len(available)))
            self.nodes[nid] = {"id": nid, "value": False, "is_input": False, "gate": gtype, "inputs": inputs}
            nid += 1

        self.output_node = nid - 1
        self.nodes[self.output_node]["is_output"] = True

    def compute(self, node_id=None):
        if node_id is None:
            node_id = self.output_node
        node = self.nodes[node_id]
        if node["is_input"]:
            return node["value"]
        vals = [self.compute(i) for i in node["inputs"]]
        g = node["gate"]
        if g == GateType.NOT:
            return not vals[0]
        elif g == GateType.AND:
            return all(vals)
        elif g == GateType.OR:
            return any(vals)
        elif g == GateType.XOR:
            return vals[0] != vals[1]
        elif g == GateType.NAND:
            return not all(vals)
        elif g == GateType.NOR:
            return not any(vals)
        return False

    def toggle(self, switch_index):
        nid = self.switches[switch_index]
        self.nodes[nid]["value"] = not self.nodes[nid]["value"]
        self.moves += 1

    def is_solved(self):
        return self.compute() == self.target


class MenuScreen(Screen):
    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        root = BoxLayout(orientation='vertical', padding=40, spacing=20)

        title = Label(text="🔐 LOGIC LOCK", font_size='32sp', bold=True, size_hint_y=None, height=100)
        root.add_widget(title)

        sub = Label(text="اختر مستوى الصعوبة", font_size='20sp', size_hint_y=None, height=50)
        root.add_widget(sub)

        btn_easy = Button(text="سهل (30 ثانية)", font_size='20sp', size_hint_y=None, height=60)
        btn_easy.bind(on_press=lambda x: self.start('easy'))
        root.add_widget(btn_easy)

        btn_medium = Button(text="متوسط (40 ثانية)", font_size='20sp', size_hint_y=None, height=60)
        btn_medium.bind(on_press=lambda x: self.start('medium'))
        root.add_widget(btn_medium)

        btn_hard = Button(text="صعب (50 ثانية)", font_size='20sp', size_hint_y=None, height=60)
        btn_hard.bind(on_press=lambda x: self.start('hard'))
        root.add_widget(btn_hard)

        btn_expert = Button(text="خبير (60 ثانية)", font_size='20sp', size_hint_y=None, height=60)
        btn_expert.bind(on_press=lambda x: self.start('expert'))
        root.add_widget(btn_expert)

        self.add_widget(root)

    def start(self, difficulty_name):
        game_screen = self.manager.get_screen('game')
        game_screen.start_game(difficulty_name)
        self.manager.current = 'game'


class GameScreen(Screen):
    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self.circuit = None
        self.time_left = 0
        self.clock_event = None
        self.diff = None

    def start_game(self, difficulty_name):
        diffs = {"easy": Difficulty.EASY, "medium": Difficulty.MEDIUM, "hard": Difficulty.HARD, "expert": Difficulty.EXPERT}
        self.diff = diffs[difficulty_name]
        self.circuit = LogicCircuit(self.diff)
        self.time_left = self.diff["time"]
        self.build_ui()
        if self.clock_event:
            self.clock_event.cancel()
        self.clock_event = Clock.schedule_interval(self.tick, 1)

    def build_ui(self):
        self.clear_widgets()
        root = BoxLayout(orientation='vertical', padding=10, spacing=10)

        header = BoxLayout(orientation='horizontal', size_hint_y=None, height=50, spacing=10)
        self.target_label = Label(text=f"الهدف: {'1' if self.circuit.target else '0'}", font_size='20sp', bold=True)
        self.output_label = Label(text=f"الناتج: {'1' if self.circuit.compute() else '0'}", font_size='20sp', bold=True)
        self.time_label = Label(text=f"الوقت: {self.time_left}s", font_size='18sp')
        self.moves_label = Label(text=f"الحركات: {self.circuit.moves}", font_size='18sp')
        header.add_widget(self.target_label)
        header.add_widget(self.output_label)
        header.add_widget(self.time_label)
        header.add_widget(self.moves_label)
        root.add_widget(header)

        sw_box = BoxLayout(orientation='vertical', size_hint_y=None, height=140, spacing=5)
        sw_box.add_widget(Label(text="المفاتيح (اضغط للتبديل):", size_hint_y=None, height=30))
        sw_grid = GridLayout(cols=min(len(self.circuit.switches), 5), spacing=5, size_hint_y=None, height=100)
        self.switch_buttons = []
        for i in range(len(self.circuit.switches)):
            btn = Button(text=f"SW{i}\n0", font_size='16sp')
            btn.bind(on_press=lambda inst, idx=i: self.toggle_switch(idx))
            self.switch_buttons.append(btn)
            sw_grid.add_widget(btn)
        sw_box.add_widget(sw_grid)
        root.add_widget(sw_box)

        root.add_widget(Label(text="البوابات المنطقية:", size_hint_y=None, height=30))
        scroll = ScrollView()
        gate_grid = GridLayout(cols=1, spacing=5, size_hint_y=None)
        gate_grid.bind(minimum_height=gate_grid.setter('height'))
        self.gate_labels = []
        for nid, node in self.circuit.nodes.items():
            if node["gate"]:
                inputs_str = ",".join(str(i) for i in node["inputs"])
                lbl = Label(text=f"{nid} [{node['gate']}]({inputs_str}) = {'1' if node['value'] else '0'}",
                           size_hint_y=None, height=30, font_size='14sp', halign='left', valign='middle')
                lbl.bind(size=lbl.setter('text_size'))
                self.gate_labels.append((nid, lbl))
                gate_grid.add_widget(lbl)
        scroll.add_widget(gate_grid)
        root.add_widget(scroll)

        ctrl = BoxLayout(orientation='horizontal', size_hint_y=None, height=50, spacing=10)
        btn_restart = Button(text="إعادة", font_size='18sp')
        btn_restart.bind(on_press=lambda x: self.start_game(self.diff["label"] if isinstance(self.diff, dict) else 'medium'))
        btn_menu = Button(text="القائمة", font_size='18sp')
        btn_menu.bind(on_press=lambda x: setattr(self.manager, 'current', 'menu'))
        ctrl.add_widget(btn_restart)
        ctrl.add_widget(btn_menu)
        root.add_widget(ctrl)

        self.add_widget(root)
        self.update_ui()

    def toggle_switch(self, idx):
        self.circuit.toggle(idx)
        self.update_ui()
        if self.circuit.is_solved():
            self.win()

    def update_ui(self):
        for i, btn in enumerate(self.switch_buttons):
            val = self.circuit.nodes[self.circuit.switches[i]]["value"]
            btn.text = f"SW{i}\n{'1' if val else '0'}"
        self.output_label.text = f"الناتج: {'1' if self.circuit.compute() else '0'}"
        self.moves_label.text = f"الحركات: {self.circuit.moves}"
        for nid, lbl in self.gate_labels:
            node = self.circuit.nodes[nid]
            lbl.text = f"{nid} [{node['gate']}]({','.join(str(i) for i in node['inputs'])}) = {'1' if node['value'] else '0'}"

    def tick(self, dt):
        self.time_left -= 1
        self.time_label.text = f"الوقت: {self.time_left}s"
        if self.time_left <= 0:
            self.lose()

    def win(self):
        if self.clock_event:
            self.clock_event.cancel()
        self.show_popup("🏆 انتصار!", f"كسرت القفل في {self.circuit.moves} حركة!")

    def lose(self):
        if self.clock_event:
            self.clock_event.cancel()
        self.show_popup("☠️ فشل", "انتهى الوقت قبل كسر القفل!")

    def show_popup(self, title, msg):
        content = BoxLayout(orientation='vertical', padding=10, spacing=10)
        content.add_widget(Label(text=msg, font_size='18sp'))
        btn = Button(text="موافق", size_hint_y=None, height=50)
        content.add_widget(btn)
        popup = Popup(title=title, content=content, size_hint=(0.85, 0.45))
        btn.bind(on_press=popup.dismiss)
        popup.open()


class LogicLockApp(App):
    def build(self):
        sm = ScreenManager()
        sm.add_widget(MenuScreen(name='menu'))
        sm.add_widget(GameScreen(name='game'))
        return sm


if __name__ == '__main__':
    LogicLockApp().run()
