/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */


package com.mycompany.restaurantfull;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

public class RestaurantFull extends JFrame {

    /* ====================== MODELS ====================== */
    static class Dish implements Serializable {
        String id, name, category, description, imagePath;
        double price; int stock;
        Dish(String id, String name, String cat, String desc, double price, int stock) { this(id,name,cat,desc,price,stock,null); }
        Dish(String id, String name, String cat, String desc, double price, int stock, String imagePath) {
            this.id=id; this.name=name; this.category=cat; this.description=desc; this.price=price; this.stock=stock; this.imagePath=imagePath;
        }
    }

    static class Customer implements Serializable {
        String id, name, phone, email;
        Customer(String id, String name, String phone, String email) { this.id=id; this.name=name; this.phone=phone; this.email=email; }
    }

    static class Reservation implements Serializable {
        String id, customerName, phone, tableNumber, status="BOOKED"; // BOOKED, SEATED, DONE, CANCELLED
        LocalDateTime dateTime; int guests;
        Reservation(String id, String nm, String ph, LocalDateTime dt, int guests, String tableNumber) {
            this.id=id; this.customerName=nm; this.phone=ph; this.dateTime=dt; this.guests=guests; this.tableNumber=tableNumber;
        }
    }

    static class OrderItem implements Serializable {
        String dishId, name; int qty; double unitPrice; String customization;
        OrderItem(String dishId, String name, int qty, double unitPrice, String customization) { this.dishId=dishId; this.name=name; this.qty=qty; this.unitPrice=unitPrice; this.customization=customization; }
        public String toString() { return name+" x"+qty+" - BDT"+String.format("%.2f",unitPrice*qty); }
    }

    static class Order implements Serializable {
        String id, customerId, table, status="PENDING", paymentMethod, staffIdAssigned=null;
        boolean paid; LocalDateTime createdAt=LocalDateTime.now(); List<OrderItem> items=new ArrayList<>(); double total;
        Order(String id, String customerId, String table, List<OrderItem> items, double total, String paymentMethod) {
            this.id=id; this.customerId=customerId; this.table=table; this.items=items; this.total=total; this.paymentMethod=paymentMethod;
        }
    }

    static class Staff implements Serializable {
        String id, name, phone, role;
        double hourlyRate, hoursWorked;
        Staff(String id, String name, String phone, String role, double rate) {
            this.id=id; this.name=name; this.phone=phone; this.role=role; this.hourlyRate=rate; this.hoursWorked=0.0;
        }
    }

    static class Store implements Serializable {
        Map<String, Dish> dishes=new LinkedHashMap<>();
        Map<String, Customer> customers=new LinkedHashMap<>();
        Map<String, Reservation> reservations=new LinkedHashMap<>();
        Map<String, Order> orders=new LinkedHashMap<>();
        Map<String, Staff> staff=new LinkedHashMap<>();
    }

    /* ====================== STATE ====================== */
    private Store store=new Store();
    private final File DATA_DIR=new File("data");
    private final File STORE_FILE=new File(DATA_DIR,"rms_store.ser");

    private final ImageManager imageManager=new ImageManager();

    // UI
    private JPanel homeGrid;
    private DefaultListModel<OrderItem> cartModel=new DefaultListModel<>();
    private JList<OrderItem> cartList;
    private JLabel totalLabel, tableStatusPanel;
    private JComboBox<String> tableSelect, categoryFilter;

    // Spinners per item
    private final Map<String, JSpinner> qtySpinners=new LinkedHashMap<>();

    // Table statuses
    private final Map<String, String> tableStatus=new LinkedHashMap<>();
    private final Map<String, JLabel> tableLabels=new LinkedHashMap<>();

    /* ====================== CTOR ====================== */
    public RestaurantFull() {
        setTitle("Shirir Tole Birir Dokan");
        setSize(1200, 820);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        loadStoreOrInit();
        ensureBDTConversion();

        for (int i=1; i<=8; i++) tableStatus.put("Table "+i, "FREE");

        initUI();

        SwingUtilities.invokeLater(this::showWelcomeOverlay);
    }

    /* ====================== PERSISTENCE ====================== */
    private void loadStoreOrInit() {
        try {
            if (STORE_FILE.exists()) {
                ObjectInputStream ois=new ObjectInputStream(new FileInputStream(STORE_FILE));
                store=(Store) ois.readObject(); ois.close();
            } else {
                initSampleData(); saveStore();
            }
        } catch (Exception e) { initSampleData(); }
    }

    private void saveStore() {
        try {
            if (!DATA_DIR.exists()) DATA_DIR.mkdirs();
            ObjectOutputStream oos=new ObjectOutputStream(new FileOutputStream(STORE_FILE));
            oos.writeObject(store); oos.close();
            JOptionPane.showMessageDialog(this, "Saved to "+STORE_FILE.getAbsolutePath());
        } catch (Exception e) { JOptionPane.showMessageDialog(this, "Failed to save: "+e.getMessage()); }
    }

    private void initSampleData() {
        final String BASE="C:\\Users\\spark\\Downloads\\Coding classes\\Java tests\\RestaurantManagementSystem\\src\\main\\java\\com\\mycompany\\restaurantmanagementsystem\\";
        // USD seed prices; converted to BDT @ 90 in ensureBDTConversion()
        addDish(new Dish("d1","Spring Rolls","Appetizers","Crispy veg spring rolls",4.99,30, BASE+"roll.png"));
        addDish(new Dish("d2","Caesar Salad","Appetizers","Romaine, parmesan, dressing",5.99,20, BASE+"salad.png"));
        addDish(new Dish("d3","Classic Burger","Main Course","Beef patty, cheese, lettuce",7.99,40, BASE+"burger.png"));
        addDish(new Dish("d4","Pizza","Main Course","Thin crust",11.99,25, BASE+"pizza.png"));
        addDish(new Dish("d5","Morog Polao","Main Course","Steamed rice with roasted chicken",8.99,30, BASE+"polao.png"));
        addDish(new Dish("d6","Cheesecake","Desserts","Creamy NY Cheesecake",6.49,15, BASE+"cheesecake.png"));
        addDish(new Dish("d7","Chocolate Brownie","Desserts","Warm brownie with ice cream",5.49,20, BASE+"brownie.png"));
        addDish(new Dish("d8","Coffee","Drinks","Freshly brewed coffee",2.99,50, BASE+"coffee.png"));
        addDish(new Dish("d9","Orange Juice","Drinks","Fresh squeezed orange juice",3.99,40, BASE+"orange juice.png"));
        addDish(new Dish("d10","Kacchi Biriyani","Main Course","Aromatic rice and tender mutton slow-cooked with rich spices",10.99,28, BASE+"kacchi.png"));

        // Sample staff with Bangla names & phones
        store.staff.put("S101", new Staff("S101","Gordon Ramesy","01711-111111","Waiter",12.50));
        store.staff.put("S102", new Staff("S102","Salt Bae","01712-222222","Waiter",11.75));
        store.staff.put("S201", new Staff("S201","Nick diGiovani","01713-333333","Chef",18.00));
    }
    private void addDish(Dish d) { store.dishes.put(d.id, d); }

    /** Convert prices to BDT @ 90 if they look like USD (all dishes priced below 60). */
    private void ensureBDTConversion() {
        if (store.dishes.isEmpty()) return;
        double max = store.dishes.values().stream().mapToDouble(di->di.price).max().orElse(0);
        if (max < 60) {
            for (Dish di : store.dishes.values()) di.price = round2(di.price * 90.0);
        }
    }

    /* ====================== UI ====================== */
    private void initUI() {
        setLayout(new BorderLayout());

        JMenuBar mb=new JMenuBar();
        JMenu file=new JMenu("File");
        JMenuItem saveAll=new JMenuItem("Save All"); saveAll.addActionListener(e->saveStore());
        JMenuItem deleteSaved=new JMenuItem("Delete Saved Data…");
        deleteSaved.addActionListener(e->{
            int c=JOptionPane.showConfirmDialog(this,"Clear orders, customers, and reservations?","Confirm",JOptionPane.YES_NO_OPTION);
            if (c==JOptionPane.YES_OPTION) {
                store.orders.clear();
                store.customers.clear();
                store.reservations.clear();
                saveStore();
                JOptionPane.showMessageDialog(this,"Orders, customers, and reservations cleared.");
            }
        });
        file.add(saveAll);
        file.add(deleteSaved);
        mb.add(file);

        JMenu admin=new JMenu("Admin");
        JMenuItem login=new JMenuItem("Admin Login"); login.addActionListener(e->doAdminLogin());
        admin.add(login); mb.add(admin);
        setJMenuBar(mb);

        JPanel top=new JPanel(new BorderLayout());
        JPanel filter=new JPanel(new FlowLayout(FlowLayout.LEFT));
        filter.add(new JLabel("Filter:"));
        categoryFilter=new JComboBox<>(new String[]{"All","Appetizers","Main Course","Desserts","Drinks"});
        categoryFilter.addActionListener(e->rebuildHomeGrid());
        filter.add(categoryFilter);
        top.add(filter, BorderLayout.WEST);

        JPanel status=new JPanel(new FlowLayout(FlowLayout.RIGHT));
        tableStatusPanel=new JLabel(getTableStatusSummary());
        status.add(tableStatusPanel);
        top.add(status, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        homeGrid=new JPanel(new WrapLayout(FlowLayout.LEFT, 12, 12));
        rebuildHomeGrid();
        JScrollPane center=new JScrollPane(homeGrid);
        center.getVerticalScrollBar().setUnitIncrement(16);
        add(center, BorderLayout.CENTER);

        JPanel right=new JPanel(new BorderLayout());
        right.setPreferredSize(new Dimension(360, getHeight()));

        JPanel cartPanel=new JPanel(new BorderLayout());
        cartPanel.setBorder(BorderFactory.createTitledBorder("Cart"));

        JButton addSelectedBtn=new JButton("Add Selected items");
        addSelectedBtn.addActionListener(e->addSelectedToCart());
        JPanel cartTop=new JPanel(new FlowLayout(FlowLayout.LEFT));
        cartTop.add(addSelectedBtn);
        cartPanel.add(cartTop, BorderLayout.NORTH);

        cartList=new JList<>(cartModel);
        cartList.setCellRenderer(new CartItemRenderer());
        cartPanel.add(new JScrollPane(cartList), BorderLayout.CENTER);

        JPanel cartBottom=new JPanel(new GridLayout(7,1,6,6));
        totalLabel=new JLabel("Total: 0.00 BDT");
        cartBottom.add(totalLabel);

        JPanel tablePick=new JPanel(new FlowLayout(FlowLayout.LEFT));
        tablePick.add(new JLabel("Table:"));
        tableSelect=new JComboBox<>(tableStatus.keySet().toArray(new String[0]));
        tablePick.add(tableSelect);
        cartBottom.add(tablePick);

        JButton removeBtn=new JButton("Remove Selected");
        removeBtn.addActionListener(e->{ var sel=cartList.getSelectedValue(); if(sel!=null){cartModel.removeElement(sel); updateTotal();}});
        cartBottom.add(removeBtn);

        JButton clearBtn=new JButton("Clear items");
        clearBtn.addActionListener(e->{ cartModel.clear(); updateTotal(); });
        cartBottom.add(clearBtn);

        JButton reserveBtn=new JButton("Make Reservation");
        reserveBtn.addActionListener(e->openReservationDialog());
        cartBottom.add(reserveBtn);

        JButton placeOrderBtn=new JButton("Place Order");
        placeOrderBtn.addActionListener(e->doPlaceOrder());
        cartBottom.add(placeOrderBtn);

        cartPanel.add(cartBottom, BorderLayout.SOUTH);
        right.add(cartPanel, BorderLayout.CENTER);
        add(right, BorderLayout.EAST);

        JPanel bottom=new JPanel(new BorderLayout());
        JPanel quick=new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton viewOrdersBtn=new JButton("View Orders"); viewOrdersBtn.addActionListener(e->openOrdersDialog());
        JButton viewReservationsBtn=new JButton("Reservations"); viewReservationsBtn.addActionListener(e->openReservationsDialog());
        quick.add(viewOrdersBtn); quick.add(viewReservationsBtn);
        bottom.add(quick, BorderLayout.WEST);

        JPanel tpanel=new JPanel(new FlowLayout(FlowLayout.RIGHT));
        tpanel.setBorder(BorderFactory.createTitledBorder("Table Status"));
        for (var e : tableStatus.entrySet()) {
            JLabel lab=new JLabel(e.getKey()+": "+e.getValue());
            lab.setBorder(new EmptyBorder(2,6,2,6));
            tpanel.add(lab);
            tableLabels.put(e.getKey(), lab);
        }
        bottom.add(tpanel, BorderLayout.EAST);

        add(bottom, BorderLayout.SOUTH);
    }

    private void rebuildHomeGrid() {
        homeGrid.removeAll();
        qtySpinners.clear();
        String cat=(String) categoryFilter.getSelectedItem();
        for (Dish d : store.dishes.values()) {
            if (!"All".equals(cat) && !d.category.equalsIgnoreCase(cat)) continue;
            homeGrid.add(createDishCard(d));
        }
        homeGrid.revalidate();
        homeGrid.repaint();
    }

    private JPanel createDishCard(Dish d) {
        JPanel p=new JPanel(new BorderLayout());
        p.setPreferredSize(new Dimension(230,260));
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color.GRAY), new EmptyBorder(10,14,12,14)));

        JLabel img=new JLabel(new ImageIcon(imageManager.getDishImage(this, d, 220, 130)));
        img.setHorizontalAlignment(SwingConstants.CENTER);
        p.add(img, BorderLayout.NORTH);

        JPanel info=new JPanel(new GridLayout(3,1,0,4));
        JLabel name=new JLabel(d.name); name.setFont(new Font("SansSerif", Font.BOLD, 14)); name.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel price=new JLabel(String.format("%.2f BDT", d.price)); price.setFont(new Font("SansSerif", Font.BOLD, 18)); price.setHorizontalAlignment(SwingConstants.CENTER); price.setBorder(new EmptyBorder(6,0,10,0));
        info.add(name); info.add(price); info.add(new JLabel(" "));
        p.add(info, BorderLayout.CENTER);

        JPanel bottom=new JPanel(new FlowLayout(FlowLayout.CENTER)); bottom.setBorder(new EmptyBorder(4,0,0,0));
        JSpinner qty=new JSpinner(new SpinnerNumberModel(0,0,Math.max(0,d.stock),1));
        qty.setPreferredSize(new Dimension(60,26));
        bottom.add(new JLabel("Qty:")); bottom.add(qty);
        p.add(bottom, BorderLayout.SOUTH);

        qtySpinners.put(d.id, qty);
        return p;
    }

    /* ====================== CART / ORDER ====================== */
    private void addSelectedToCart() {
        boolean added=false;
        Map<String, Integer> inCart=new HashMap<>();
        for (int i=0;i<cartModel.size();i++) inCart.merge(cartModel.get(i).dishId, cartModel.get(i).qty, Integer::sum);

        StringBuilder errors=new StringBuilder();
        for (var e : qtySpinners.entrySet()) {
            String dishId=e.getKey();
            int q=(Integer) e.getValue().getValue();
            if (q<=0) continue;

            Dish d=store.dishes.get(dishId);
            int already=inCart.getOrDefault(dishId, 0);
            if (q+already>d.stock) {
                errors.append(String.format("• %s: only %d left (you tried %d; in cart %d)\n", d.name, d.stock, q, already));
                continue;
            }
            mergeIntoCart(d, q);
            inCart.merge(dishId, q, Integer::sum);
            e.getValue().setValue(0);
            added=true;
        }
        if (errors.length()>0) JOptionPane.showMessageDialog(this, "Some items exceeded stock:\n\n"+errors);
        if (!added && errors.length()==0) JOptionPane.showMessageDialog(this, "Set quantities first, then click Add Selected to Cart.");
        updateTotal();
    }

    private void mergeIntoCart(Dish d, int qty) {
        for (int i=0;i<cartModel.size();i++) {
            OrderItem it=cartModel.get(i);
            if (it.dishId.equals(d.id)) { it.qty+=qty; cartModel.set(i, it); return; }
        }
        cartModel.addElement(new OrderItem(d.id, d.name, qty, d.price, ""));
    }

    private void doPlaceOrder() {
        if (cartModel.isEmpty()) { JOptionPane.showMessageDialog(this, "Cart empty"); return; }

        String table=(String) tableSelect.getSelectedItem();
        if (isTableBlockedByReservation(table)) {
            JOptionPane.showMessageDialog(this,
                    "This table has an active reservation today.\n" +
                            "Go to Reservations → select the reservation → click \"Seat & Order\" to start ordering for this table.");
            return;
        }

        Map<String,Integer> needed=new HashMap<>();
        for (int i=0;i<cartModel.size();i++) needed.merge(cartModel.get(i).dishId, cartModel.get(i).qty, Integer::sum);

        StringBuilder errors=new StringBuilder();
        for (var e : needed.entrySet()) {
            Dish d=store.dishes.get(e.getKey());
            if (d!=null && e.getValue()>d.stock) errors.append(String.format("• %s: only %d left, in cart %d\n", d.name, d.stock, e.getValue()));
        }
        if (errors.length()>0) { JOptionPane.showMessageDialog(this, "Insufficient stock:\n\n"+errors); return; }

        List<OrderItem> items=Collections.list(cartModel.elements());
        double total=items.stream().mapToDouble(it->it.unitPrice*it.qty).sum();

        String[] pm={"Cash","Card","Online Payment"};
        String payment=(String) JOptionPane.showInputDialog(this, "Select payment method", "Payment", JOptionPane.PLAIN_MESSAGE, null, pm, pm[0]);
        if (payment==null) return;

        String custId=generateRandomCustomerId();
        store.customers.putIfAbsent(custId, new Customer(custId, "Guest-"+custId, "", ""));

        String orderId="O"+System.currentTimeMillis()%100000+(int)(Math.random()*90);
        Order ord=new Order(orderId, custId, table, new ArrayList<>(items), total, payment);
        ord.paid=true; ord.status="PENDING";
        store.orders.put(ord.id, ord);

        for (OrderItem it : items) {
            Dish d=store.dishes.get(it.dishId);
            if (d!=null) d.stock=Math.max(0, d.stock-it.qty);
        }

        showReceiptPopup(ord);
        cartModel.clear(); updateTotal(); rebuildHomeGrid();
        updateTableStatusAfterOrder(table);
    }

    private void showReceiptPopup(Order ord) {
        JDialog dlg=new JDialog(this, "Bill Receipt - "+ord.id, true);
        dlg.setSize(480,520); dlg.setLocationRelativeTo(this);

        JTextArea area=new JTextArea(); area.setEditable(false);
        StringBuilder sb=new StringBuilder();
        sb.append("------- BILL RECEIPT -------\n")
          .append("Order ID: ").append(ord.id).append("\n")
          .append("Customer ID: ").append(ord.customerId).append("\n")
          .append("Table: ").append(ord.table).append("\n")
          .append("Date: ").append(ord.createdAt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append("\n\n")
          .append(String.format("%-20s %3s %12s\n","Item","Qty","Price (BDT)"))
          .append("----------------------------------------\n");
        for (OrderItem it : ord.items) sb.append(String.format("%-20s %3d %12.2f\n", it.name, it.qty, it.unitPrice*it.qty));
        sb.append("----------------------------------------\n")
          .append(String.format("Total: %.2f BDT\n", ord.total))
          .append("Payment Method: ").append(ord.paymentMethod).append("\n")
          .append("-------------------------------\nThank you! Visit again.\n");
        area.setText(sb.toString());

        JPanel p=new JPanel(new BorderLayout());
        p.add(new JScrollPane(area), BorderLayout.CENTER);

        JPanel btns=new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton printBtn=new JButton("Print"); printBtn.addActionListener(e->JOptionPane.showMessageDialog(dlg, "Printing...."));
        JButton close=new JButton("Close"); close.addActionListener(e->dlg.dispose());
        btns.add(printBtn); btns.add(close);
        p.add(btns, BorderLayout.SOUTH);

        dlg.getContentPane().add(p); dlg.setVisible(true);
    }

    /* ====================== TABLE AGG ====================== */
    private static class TableAgg {
        String table;
        List<String> itemLines = new ArrayList<>();
        double total = 0.0;
        boolean anyPending = false;
        boolean allPaid = true;
        String staff = "-";
        String idSummary = "";
        String customerSummary = "";
        LocalDateTime latest = null;
    }
    private LinkedHashMap<String, TableAgg> aggregateOrdersByTable() {
        LinkedHashMap<String, TableAgg> map = new LinkedHashMap<>();
        for (Order o : store.orders.values()) {
            String key = o.table==null? "Unknown" : o.table;
            TableAgg a = map.computeIfAbsent(key,k->{ TableAgg x=new TableAgg(); x.table=k; return x;});
            String itemsLine = o.items.stream().map(it->it.name+" x"+it.qty).collect(Collectors.joining(", "));
            if (!itemsLine.isEmpty()) a.itemLines.add(itemsLine);
            a.total += o.total;
            if (!"SERVED".equals(o.status) && !"CANCELLED".equals(o.status)) a.anyPending = true;
            if (!o.paid) a.allPaid = false;
            String staffName = (o.staffIdAssigned==null) ? "-" : Optional.ofNullable(store.staff.get(o.staffIdAssigned)).map(s->s.name).orElse("-");
            if (a.staff.equals("-")) a.staff = staffName;
            else if (!a.staff.equals(staffName)) a.staff = "Multiple";
            a.idSummary = a.idSummary.isEmpty()? o.id : a.idSummary + ", " + o.id;
            a.customerSummary = a.customerSummary.isEmpty()? o.customerId : a.customerSummary + ", " + o.customerId;
            if (a.latest==null || o.createdAt.isAfter(a.latest)) a.latest=o.createdAt;
        }
        return map;
    }

    /* ====================== ORDERS DIALOG (GROUPED + EXPANDABLE LIST) ====================== */
    private void openOrdersDialog() {
        JDialog d=new JDialog(this, "Orders", true);
        d.setSize(1150,620); d.setLocationRelativeTo(this);

        String[] cols={"ID","Customer","Table","Items (preview)","Total (BDT)","Status","Paid","Created","Staff"};
        DefaultTableModel tm=new DefaultTableModel(cols, 0) { public boolean isCellEditable(int r,int c){ return false; } };
        JTable table=new JTable(tm);

        // Right-side expandable details panel
        JTextArea details=new JTextArea();
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        JScrollPane detailsScroll=new JScrollPane(details);

        JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(table), detailsScroll);
        split.setResizeWeight(0.65);
        d.add(split, BorderLayout.CENTER);

        // Fill table
        LinkedHashMap<String, TableAgg> map = populateOrdersTableGroupedByTable(tm);

        // Selection -> show details
        table.getSelectionModel().addListSelectionListener(e->{
            int r=table.getSelectedRow(); if(r<0) return;
            String tname=(String) tm.getValueAt(r,2);
            TableAgg a = map.get(tname);
            if (a==null) { details.setText(""); return; }
            StringBuilder sb=new StringBuilder();
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            sb.append("Table: ").append(a.table).append("\n")
              .append("Orders: ").append(a.idSummary).append("\n")
              .append("Customers: ").append(a.customerSummary).append("\n")
              .append("Latest: ").append(a.latest==null?"-":a.latest.format(fmt)).append("\n")
              .append("Status: ").append(a.anyPending?"PENDING":"SERVED").append("   Paid: ").append(a.allPaid?"Yes":"No").append("\n")
              .append("Staff: ").append(a.staff).append("\n\n")
              .append("Items:\n");
            for (String line : a.itemLines) sb.append(" • ").append(line).append("\n");
            sb.append("\nTotal: ").append(String.format("%.2f BDT", a.total));
            details.setText(sb.toString());
            details.setCaretPosition(0);
        });

        // Buttons
        JButton btnServed=new JButton("Mark as Served");
        JButton btnPending=new JButton("Mark as Pending");
        JButton btnPopout=new JButton("Open in Window");
        JButton btnDeleteOrder=new JButton("Delete Order…"); // NEW: delete individual order

        btnServed.addActionListener(e->{
            int r=table.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select a row"); return; }
            String tname=(String) tm.getValueAt(r,2);
            for (Order o : store.orders.values()) if (tname.equals(o.table) && !"CANCELLED".equals(o.status)) o.status="SERVED";
            maybeCompleteSeatedReservationIfNoActiveOrders(tname);
            recomputeTableStatuses(); refreshTableLabels();
            tm.setRowCount(0); map.clear(); map.putAll(populateOrdersTableGroupedByTable(tm));
            table.getSelectionModel().setSelectionInterval(Math.min(r, tm.getRowCount()-1), Math.min(r, tm.getRowCount()-1));
        });

        btnPending.addActionListener(e->{
            int r=table.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select a row"); return; }
            String tname=(String) tm.getValueAt(r,2);
            for (Order o : store.orders.values()) if (tname.equals(o.table) && !"CANCELLED".equals(o.status)) o.status="PENDING";
            recomputeTableStatuses(); refreshTableLabels();
            tm.setRowCount(0); map.clear(); map.putAll(populateOrdersTableGroupedByTable(tm));
            table.getSelectionModel().setSelectionInterval(Math.min(r, tm.getRowCount()-1), Math.min(r, tm.getRowCount()-1));
        });

        btnPopout.addActionListener(e->{
            int r=table.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select a row"); return; }
            JTextArea big=new JTextArea(details.getText()); big.setEditable(false); big.setLineWrap(true); big.setWrapStyleWord(true);
            JScrollPane sc=new JScrollPane(big);
            sc.setPreferredSize(new Dimension(700, 500));
            JOptionPane.showMessageDialog(d, sc, "Details", JOptionPane.PLAIN_MESSAGE);
        });

        btnDeleteOrder.addActionListener(e->{
            int r=table.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select a row"); return; }
            String idsJoined=(String) tm.getValueAt(r,0);
            String[] ids=Arrays.stream(idsJoined.split(",")).map(String::trim).filter(s->!s.isEmpty()).toArray(String[]::new);
            if (ids.length==0){ JOptionPane.showMessageDialog(d,"No orders found."); return; }
            String pick=(String) JOptionPane.showInputDialog(d,"Select order to delete","Delete Order",JOptionPane.PLAIN_MESSAGE,null,ids,ids[0]);
            if (pick==null) return;
            store.orders.remove(pick);
            recomputeTableStatuses(); refreshTableLabels();
            tm.setRowCount(0); map.clear(); map.putAll(populateOrdersTableGroupedByTable(tm));
        });

        JPanel south=new JPanel(new FlowLayout(FlowLayout.LEFT));
        south.add(btnServed); south.add(btnPending); south.add(btnPopout); south.add(btnDeleteOrder);
        d.add(south, BorderLayout.SOUTH);

        d.setVisible(true);
    }

    /** Fills the grouped table and returns the computed map so the details pane can use it. */
    private LinkedHashMap<String, TableAgg> populateOrdersTableGroupedByTable(DefaultTableModel tm) {
        LinkedHashMap<String, TableAgg> map = aggregateOrdersByTable();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        for (TableAgg a : map.values()) {
            String itemsJoined = String.join(" | ", a.itemLines);
            String preview = itemsJoined.length() > 60 ? itemsJoined.substring(0,57)+"..." : itemsJoined;
            String status = a.anyPending ? "PENDING" : "SERVED";
            String created = a.latest==null ? "-" : a.latest.format(fmt);
            tm.addRow(new Object[]{
                a.idSummary, a.customerSummary, a.table, preview, String.format("%.2f", a.total),
                status, a.allPaid?"Yes":"No", created, a.staff
            });
        }
        return map;
    }

    /* ====================== RESERVATIONS ====================== */
    private void openReservationsDialog() {
        JDialog d=new JDialog(this, "Reservations", true);
        d.setSize(800,520); d.setLocationRelativeTo(this);

        String[] cols={"ID","Customer","Phone","DateTime","Guests","Table No","Status"};
        DefaultTableModel tm=new DefaultTableModel(cols, 0) { public boolean isCellEditable(int r,int c){ return false; } };
        JTable t=new JTable(tm);

        Runnable reload = () -> {
            tm.setRowCount(0);
            for (Reservation r : store.reservations.values()) {
                tm.addRow(new Object[]{
                    r.id, r.customerName, r.phone,
                    r.dateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                    r.guests, r.tableNumber, r.status
                });
            }
        };
        reload.run();

        d.add(new JScrollPane(t), BorderLayout.CENTER);

        JButton btnSeatOrder=new JButton("Seat & Order");
        JButton btnClose=new JButton("Close");
        JButton btnCancel=new JButton("Cancel Reservation");

        btnSeatOrder.addActionListener(e->{
            int row=t.getSelectedRow();
            if (row==-1) { JOptionPane.showMessageDialog(d, "Select a reservation first"); return; }
            String rid=(String) tm.getValueAt(row,0);
            Reservation r=store.reservations.get(rid);
            if (r==null) return;

            r.status="SEATED";
            tableSelect.setSelectedItem("Table "+r.tableNumber);
            recomputeTableStatuses(); refreshTableLabels();

            JOptionPane.showMessageDialog(d, "Table "+r.tableNumber+" seated. Add items in Cart and click Place Order.");
            reload.run();
        });

        btnCancel.addActionListener(e->{
            int row=t.getSelectedRow();
            if (row==-1) { JOptionPane.showMessageDialog(d, "Select a reservation first"); return; }
            String rid=(String) tm.getValueAt(row,0);
            Reservation r=store.reservations.get(rid);
            if (r!=null){ r.status="CANCELLED"; }
            reload.run();
        });

        btnClose.addActionListener(e->d.dispose());

        JPanel south=new JPanel(new FlowLayout(FlowLayout.LEFT));
        south.add(btnSeatOrder); south.add(btnCancel); south.add(btnClose);
        d.add(south, BorderLayout.SOUTH);

        d.setVisible(true);
    }

    private void openReservationDialog() {
        JDialog d=new JDialog(this, "Make Reservation", true);
        d.setSize(520,420); d.setLocationRelativeTo(this);

        JPanel p=new JPanel(new GridLayout(8,2,8,8));
        p.setBorder(new EmptyBorder(10,10,10,10));

        JTextField name=new JTextField();
        JTextField phone=new JTextField();
        JTextField dateField=new JTextField(LocalDate.now().toString());
        JTextField timeField=new JTextField("19:00");
        JSpinner guests=new JSpinner(new SpinnerNumberModel(2,1,20,1));
        JSpinner tableNum=new JSpinner(new SpinnerNumberModel(1,1,50,1));

        p.add(new JLabel("Customer Name:")); p.add(name);
        p.add(new JLabel("Phone:")); p.add(phone);
        p.add(new JLabel("Date (YYYY-MM-DD):")); p.add(dateField);
        p.add(new JLabel("Time (HH:mm):")); p.add(timeField);
        p.add(new JLabel("Guests:")); p.add(guests);
        p.add(new JLabel("Table Number:")); p.add(tableNum);

        JButton book=new JButton("Book");
        JButton cancel=new JButton("Cancel");

        book.addActionListener(e->{
            try {
                String nm=name.getText().trim(), ph=phone.getText().trim();
                LocalDate dte=LocalDate.parse(dateField.getText().trim());
                String tstr=timeField.getText().trim();
                if (!tstr.matches("\\d\\d:\\d\\d")) { JOptionPane.showMessageDialog(d,"Time must be HH:mm"); return; }
                LocalDateTime dt=LocalDateTime.of(dte, LocalTime.parse(tstr));
                int g=(Integer) guests.getValue();
                String tableNo=String.valueOf((Integer)tableNum.getValue());

                if (nm.isEmpty() || ph.isEmpty()) { JOptionPane.showMessageDialog(d, "Name and phone required"); return; }

                for (Reservation r : store.reservations.values()) {
                    if (r.dateTime.equals(dt) && r.tableNumber.equals(tableNo)) {
                        JOptionPane.showMessageDialog(d,"Conflict: that table is already booked at that time.");
                        return;
                    }
                }

                String id="R"+System.currentTimeMillis()%100000+(int)(Math.random()*90);
                Reservation res=new Reservation(id, nm, ph, dt, g, tableNo);
                store.reservations.put(res.id, res);

                markTableReservedNow(tableNo);
                JOptionPane.showMessageDialog(d, "Reservation made. ID: "+res.id);
                d.dispose();
            } catch (Exception ex) { JOptionPane.showMessageDialog(d, "Invalid data: "+ex.getMessage()); }
        });

        cancel.addActionListener(e->d.dispose());

        JPanel btns=new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.add(book); btns.add(cancel);

        d.getContentPane().add(p, BorderLayout.CENTER);
        d.getContentPane().add(btns, BorderLayout.SOUTH);
        d.setVisible(true);
    }

    /* ====================== ADMIN (Orders/Menu/Customers/Staff/Reports/Reservations) ====================== */
    private void doAdminLogin() {
        JPasswordField pf=new JPasswordField();
        if (JOptionPane.showConfirmDialog(this, pf, "Enter admin password:", JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION) {
            if ("123".equals(new String(pf.getPassword()))) openAdminPanel();
            else JOptionPane.showMessageDialog(this, "Wrong password");
        }
    }

    private void openAdminPanel() {
        JDialog d=new JDialog(this, "Admin Panel", true);
        d.setSize(1100,720); d.setLocationRelativeTo(this);
        JTabbedPane tabs=new JTabbedPane();

        /* ----------- Orders tab (with Delete Order) ----------- */
        String[] orderCols={"ID","Customer","Table","Items (preview)","Total (BDT)","Status","Paid","Created","Staff"};
        DefaultTableModel orderModel=new DefaultTableModel(orderCols,0){ public boolean isCellEditable(int r,int c){return false;} };
        JTable orderTable=new JTable(orderModel);
        LinkedHashMap<String, TableAgg> ordersAgg = populateOrdersTableGroupedByTable(orderModel);

        JPanel orderP=new JPanel(new BorderLayout());
        orderP.add(new JScrollPane(orderTable), BorderLayout.CENTER);
        JPanel orderBtns=new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton reload=new JButton("Reload");
        reload.addActionListener(e->{ recomputeTableStatuses(); refreshTableLabels(); d.dispose(); openAdminPanel(); });
        JComboBox<String> staffPicker=new JComboBox<>(store.staff.values().stream().map(s->s.id+" - "+s.name).toArray(String[]::new));
        JButton assign=new JButton("Assign to Staff");
        JButton unassign=new JButton("Unassign");
        JButton deleteOrderBtn=new JButton("Delete Order…");

        assign.addActionListener(e->{
            int r=orderTable.getSelectedRow(); if(r==-1){JOptionPane.showMessageDialog(d,"Select a row"); return;}
            String tname=(String) orderModel.getValueAt(r,2);
            String sel=(String) staffPicker.getSelectedItem(); if(sel==null){JOptionPane.showMessageDialog(d,"No staff"); return;}
            String sid=sel.split(" - ")[0];
            for (Order o: store.orders.values()) if (tname.equals(o.table)) o.staffIdAssigned=sid;
            orderModel.setValueAt(store.staff.get(sid).name, r, 8);
        });
        unassign.addActionListener(e->{
            int r=orderTable.getSelectedRow(); if(r==-1){JOptionPane.showMessageDialog(d,"Select a row"); return;}
            String tname=(String) orderModel.getValueAt(r,2);
            for (Order o: store.orders.values()) if (tname.equals(o.table)) o.staffIdAssigned=null;
            orderModel.setValueAt("-", r, 8);
        });
        deleteOrderBtn.addActionListener(e->{
            int r=orderTable.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select a row"); return; }
            String tname=(String) orderModel.getValueAt(r,2);
            TableAgg a = ordersAgg.get(tname);
            if (a==null || a.idSummary.isEmpty()){ JOptionPane.showMessageDialog(d,"No orders found."); return; }
            String[] ids=Arrays.stream(a.idSummary.split(",")).map(String::trim).toArray(String[]::new);
            String pick=(String) JOptionPane.showInputDialog(d,"Select order to delete","Delete Order",JOptionPane.PLAIN_MESSAGE,null,ids,ids[0]);
            if (pick==null) return;
            store.orders.remove(pick);
            recomputeTableStatuses(); refreshTableLabels();
            orderModel.setRowCount(0);
            ordersAgg.clear();
            ordersAgg.putAll(populateOrdersTableGroupedByTable(orderModel));
        });

        orderBtns.add(reload); orderBtns.add(new JLabel("Staff:")); orderBtns.add(staffPicker); orderBtns.add(assign); orderBtns.add(unassign); orderBtns.add(deleteOrderBtn);
        orderP.add(orderBtns, BorderLayout.NORTH);
        tabs.add("Orders", orderP);

        /* ----------- Menu Management tab ----------- */
        String[] menuCols={"ID","Name","Category","Price (BDT)","Stock"};
        DefaultTableModel menuModel=new DefaultTableModel(menuCols,0){ public boolean isCellEditable(int r,int c){return false;} };
        JTable menuT=new JTable(menuModel);
        store.dishes.values().forEach(di->menuModel.addRow(new Object[]{di.id,di.name,di.category,String.format("%.2f",di.price),di.stock}));
        JPanel menuP=new JPanel(new BorderLayout());
        menuP.add(new JScrollPane(menuT), BorderLayout.CENTER);
        JPanel menuBtns=new JPanel();
        JButton add=new JButton("Add Dish"), edit=new JButton("Edit Selected"), del=new JButton("Delete Selected");
        add.addActionListener(e->{
            JTextField name=new JTextField(),cat=new JTextField(),desc=new JTextField(),price=new JTextField(),stock=new JTextField(),img=new JTextField();
            Object[] form={"Name:",name,"Category:",cat,"Description:",desc,"Price (BDT):",price,"Stock:",stock,"Image Path (optional):",img};
            if (JOptionPane.showConfirmDialog(d, form, "Add Dish", JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION) {
                try {
                    Dish nd=new Dish("d"+System.currentTimeMillis()%100000, name.getText().trim(), cat.getText().trim(), desc.getText().trim(),
                            Double.parseDouble(price.getText().trim()), Integer.parseInt(stock.getText().trim()),
                            img.getText().trim().isEmpty()?null:img.getText().trim());
                    store.dishes.put(nd.id, nd);
                    menuModel.addRow(new Object[]{nd.id,nd.name,nd.category,String.format("%.2f",nd.price),nd.stock});
                    repaintHomeGridAfterChange();
                } catch (Exception ex) { JOptionPane.showMessageDialog(d, "Invalid input"); }
            }
        });
        edit.addActionListener(e->{
            int r=menuT.getSelectedRow(); if(r==-1){JOptionPane.showMessageDialog(d,"Select item"); return;}
            String did=(String) menuModel.getValueAt(r,0); Dish dd=store.dishes.get(did);
            JTextField name=new JTextField(dd.name),cat=new JTextField(dd.category),desc=new JTextField(dd.description),price=new JTextField(String.valueOf(dd.price)),stock=new JTextField(String.valueOf(dd.stock)),img=new JTextField(dd.imagePath==null?"":dd.imagePath);
            Object[] form={"Name:",name,"Category:",cat,"Description:",desc,"Price (BDT):",price,"Stock:",stock,"Image Path (optional):",img};
            if (JOptionPane.showConfirmDialog(d, form, "Edit Dish", JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION) {
                try {
                    dd.name=name.getText().trim(); dd.category=cat.getText().trim(); dd.description=desc.getText().trim();
                    dd.price=Double.parseDouble(price.getText().trim()); dd.stock=Integer.parseInt(stock.getText().trim());
                    dd.imagePath=img.getText().trim().isEmpty()?null:img.getText().trim();
                    menuModel.setValueAt(dd.name, r, 1); menuModel.setValueAt(dd.category, r, 2);
                    menuModel.setValueAt(String.format("%.2f",dd.price), r, 3); menuModel.setValueAt(dd.stock, r, 4);
                    repaintHomeGridAfterChange();
                } catch (Exception ex) { JOptionPane.showMessageDialog(d,"Invalid input"); }
            }
        });
        del.addActionListener(e->{
            int r=menuT.getSelectedRow(); if(r==-1) return;
            String did=(String) menuModel.getValueAt(r,0);
            store.dishes.remove(did);
            menuModel.removeRow(r);
            repaintHomeGridAfterChange();
        });
        menuBtns.add(add); menuBtns.add(edit); menuBtns.add(del);
        menuP.add(menuBtns, BorderLayout.SOUTH);
        tabs.add("Menu Management", menuP);

        /* ----------- Customers tab ----------- */
        JPanel customersP=new JPanel(new BorderLayout());
        DefaultTableModel custModel=new DefaultTableModel(new String[]{"ID","Name","Phone","Email"},0){ public boolean isCellEditable(int r,int c){return false;} };
        store.customers.values().forEach(c->custModel.addRow(new Object[]{c.id,c.name,c.phone,c.email}));
        customersP.add(new JScrollPane(new JTable(custModel)), BorderLayout.CENTER);
        tabs.add("Customers", customersP);

        /* ----------- Staff Management tab (detailed) ----------- */
        JPanel staffP=new JPanel(new BorderLayout());
        String[] staffCols={"ID","Name","Phone","Role","Hourly Rate","Hours Worked","Wages (calc)"};
        DefaultTableModel staffModel=new DefaultTableModel(staffCols,0){ public boolean isCellEditable(int r,int c){ return false; } };
        JTable staffTable=new JTable(staffModel);
        Runnable reloadStaff=()->{
            staffModel.setRowCount(0);
            store.staff.values().forEach(s->{
                double wages = round2(s.hourlyRate * s.hoursWorked);
                staffModel.addRow(new Object[]{s.id,s.name,s.phone,s.role,String.format("%.2f",s.hourlyRate),String.format("%.2f",s.hoursWorked),String.format("%.2f",wages)});
            });
        };
        reloadStaff.run();

        JPanel staffBtns = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton addStaff = new JButton("Add Staff");
        JButton editStaff = new JButton("Edit Selected");
        JButton fireStaff = new JButton("FIRE!");
        JButton logPlus = new JButton("Log +1 hr");
        JButton logSet = new JButton("Set Hours…");
        JButton payReset = new JButton("Pay & Reset Hours");
        JButton calcWages = new JButton("Recalculate");

        addStaff.addActionListener(e->{
            JTextField name = new JTextField(randomBanglaName());
            JTextField phone = new JTextField();
            JTextField role = new JTextField("Waiter");
            JTextField rate = new JTextField("12.50");
            Object[] form={"Name :",name,"Phone:",phone,"Role:",role,"Hourly Rate:",rate,
                    new JLabel("(Tip: Change the name or keep the suggested Bangla name.)")};
            if (JOptionPane.showConfirmDialog(d, form, "Add Staff", JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION) {
                try{
                    String id="S"+(100+new Random().nextInt(900));
                    Staff s=new Staff(id, name.getText().trim(), phone.getText().trim(), role.getText().trim(), Double.parseDouble(rate.getText().trim()));
                    store.staff.put(id,s);
                    reloadStaff.run();
                }catch(Exception ex){ JOptionPane.showMessageDialog(d,"Invalid input"); }
            }
        });

        editStaff.addActionListener(e->{
            int r=staffTable.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select staff"); return; }
            String sid=(String) staffModel.getValueAt(r,0);
            Staff s=store.staff.get(sid); if(s==null) return;
            JTextField name=new JTextField(s.name);
            JTextField phone=new JTextField(s.phone);
            JTextField role=new JTextField(s.role);
            JTextField rate=new JTextField(String.valueOf(s.hourlyRate));
            Object[] form={"Name:",name,"Phone:",phone,"Role:",role,"Hourly Rate:",rate};
            if (JOptionPane.showConfirmDialog(d, form, "Edit Staff", JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){
                try{
                    s.name=name.getText().trim(); s.phone=phone.getText().trim(); s.role=role.getText().trim();
                    s.hourlyRate=Double.parseDouble(rate.getText().trim());
                    reloadStaff.run();
                }catch(Exception ex){ JOptionPane.showMessageDialog(d,"Invalid input"); }
            }
        });

        fireStaff.addActionListener(e->{
            int r=staffTable.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select staff"); return; }
            String sid=(String) staffModel.getValueAt(r,0);
            int c=JOptionPane.showConfirmDialog(d,"Fire "+store.staff.get(sid).name+"?","Confirm",JOptionPane.YES_NO_OPTION);
            if (c==JOptionPane.YES_OPTION){ store.staff.remove(sid); reloadStaff.run(); }
        });

        logPlus.addActionListener(e->{
            int r=staffTable.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select staff"); return; }
            String sid=(String) staffModel.getValueAt(r,0);
            Staff s=store.staff.get(sid); s.hoursWorked = round2(s.hoursWorked + 1.0);
            reloadStaff.run();
        });

        logSet.addActionListener(e->{
            int r=staffTable.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select staff"); return; }
            String sid=(String) staffModel.getValueAt(r,0);
            Staff s=store.staff.get(sid);
            String val=JOptionPane.showInputDialog(d,"Set hours worked for "+s.name, String.valueOf(s.hoursWorked));
            if (val==null) return;
            try{ s.hoursWorked = round2(Double.parseDouble(val)); reloadStaff.run(); }catch(Exception ex){ JOptionPane.showMessageDialog(d,"Invalid number"); }
        });

        payReset.addActionListener(e->{
            int r=staffTable.getSelectedRow(); if(r==-1){ JOptionPane.showMessageDialog(d,"Select staff"); return; }
            String sid=(String) staffModel.getValueAt(r,0);
            Staff s=store.staff.get(sid);
            double wages = round2(s.hourlyRate * s.hoursWorked);
            int c=JOptionPane.showConfirmDialog(d,"Pay "+s.name+" wages: "+wages+" BDT and reset hours?","Confirm",JOptionPane.YES_NO_OPTION);
            if (c==JOptionPane.YES_OPTION){ s.hoursWorked=0; reloadStaff.run(); }
        });

        calcWages.addActionListener(e->reloadStaff.run());

        staffBtns.add(addStaff); staffBtns.add(editStaff); staffBtns.add(fireStaff);
        staffBtns.add(new JSeparator(SwingConstants.VERTICAL));
        staffBtns.add(logPlus); staffBtns.add(logSet); staffBtns.add(payReset); staffBtns.add(calcWages);

        staffP.add(staffBtns, BorderLayout.NORTH);
        staffP.add(new JScrollPane(staffTable), BorderLayout.CENTER);
        tabs.add("Staff Management", staffP);

        /* ----------- Reservations tab (view/manage) ----------- */
        JPanel resTab=new JPanel(new BorderLayout());
        String[] rcols={"ID","Customer","Phone","DateTime","Guests","Table No","Status"};
        DefaultTableModel rmodel=new DefaultTableModel(rcols,0){ public boolean isCellEditable(int r,int c){ return false; } };
        JTable rtable=new JTable(rmodel);
        Runnable reloadRes=()->{
            rmodel.setRowCount(0);
            for (Reservation r: store.reservations.values()) {
                rmodel.addRow(new Object[]{
                        r.id, r.customerName, r.phone,
                        r.dateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                        r.guests, r.tableNumber, r.status
                });
            }
        };
        reloadRes.run();
        JPanel rbtns=new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton seatOrder=new JButton("Seat & Order");
        JButton cancelRes=new JButton("Cancel Reservation");
        seatOrder.addActionListener(e->{
            int row=rtable.getSelectedRow();
            if (row==-1) { JOptionPane.showMessageDialog(d, "Select a reservation first"); return; }
            String rid=(String) rmodel.getValueAt(row,0);
            Reservation r=store.reservations.get(rid);
            if (r!=null) {
                r.status="SEATED";
                tableSelect.setSelectedItem("Table "+r.tableNumber);
                recomputeTableStatuses(); refreshTableLabels();
                JOptionPane.showMessageDialog(d, "Table "+r.tableNumber+" seated. Add items in Cart and click Place Order.");
                reloadRes.run();
            }
        });
        cancelRes.addActionListener(e->{
            int row=rtable.getSelectedRow();
            if (row==-1) { JOptionPane.showMessageDialog(d, "Select a reservation first"); return; }
            String rid=(String) rmodel.getValueAt(row,0);
            Reservation r=store.reservations.get(rid);
            if (r!=null){ r.status="CANCELLED"; reloadRes.run(); }
        });
        rbtns.add(seatOrder); rbtns.add(cancelRes);
        resTab.add(rbtns, BorderLayout.NORTH);
        resTab.add(new JScrollPane(rtable), BorderLayout.CENTER);
        tabs.add("Reservations", resTab);

        /* ----------- Make Reservation tab ----------- */
        JPanel makeRes=new JPanel(new BorderLayout());
        JPanel form=new JPanel(new GridLayout(7,2,8,8));
        form.setBorder(new EmptyBorder(10,10,10,10));
        JTextField cname=new JTextField();
        JTextField cphone=new JTextField();
        JTextField cdate=new JTextField(LocalDate.now().toString());
        JTextField ctime=new JTextField("19:00");
        JSpinner cguests=new JSpinner(new SpinnerNumberModel(2,1,20,1));
        JSpinner ctable=new JSpinner(new SpinnerNumberModel(1,1,50,1));
        form.add(new JLabel("Customer Name:")); form.add(cname);
        form.add(new JLabel("Phone:")); form.add(cphone);
        form.add(new JLabel("Date (YYYY-MM-DD):")); form.add(cdate);
        form.add(new JLabel("Time (HH:mm):")); form.add(ctime);
        form.add(new JLabel("Guests:")); form.add(cguests);
        form.add(new JLabel("Table Number:")); form.add(ctable);
        JButton bookBtn=new JButton("Book");
        bookBtn.addActionListener(e->{
            try{
                String nm=cname.getText().trim(), ph=cphone.getText().trim();
                LocalDate dte=LocalDate.parse(cdate.getText().trim());
                String tstr=ctime.getText().trim();
                if (!tstr.matches("\\d\\d:\\d\\d")) { JOptionPane.showMessageDialog(d,"Time must be HH:mm"); return; }
                LocalDateTime dt=LocalDateTime.of(dte, LocalTime.parse(tstr));
                int g=(Integer)cguests.getValue();
                String tableNo=String.valueOf((Integer)ctable.getValue());
                if (nm.isEmpty() || ph.isEmpty()) { JOptionPane.showMessageDialog(d, "Name and phone required"); return; }
                for (Reservation r : store.reservations.values())
                    if (r.dateTime.equals(dt) && r.tableNumber.equals(tableNo)) { JOptionPane.showMessageDialog(d,"Conflict: that table is already booked at that time."); return; }
                String id="R"+System.currentTimeMillis()%100000+(int)(Math.random()*90);
                Reservation res=new Reservation(id,nm,ph,dt,g,tableNo);
                store.reservations.put(res.id,res);
                markTableReservedNow(tableNo);
                JOptionPane.showMessageDialog(d,"Reservation made. ID: "+res.id);
                cname.setText(""); cphone.setText("");
            }catch(Exception ex){ JOptionPane.showMessageDialog(d,"Invalid data: "+ex.getMessage()); }
        });
        JPanel bookWrap=new JPanel(new FlowLayout(FlowLayout.RIGHT)); bookWrap.add(bookBtn);
        makeRes.add(form, BorderLayout.CENTER); makeRes.add(bookWrap, BorderLayout.SOUTH);
        tabs.add("Make Reservation", makeRes);

        /* ----------- Reports tab ----------- */
        JPanel repP=new JPanel(new BorderLayout());
        JTextArea repArea=new JTextArea(); repArea.setEditable(false);
        JButton daily=new JButton("Daily"), monthly=new JButton("Monthly");
        daily.addActionListener(e->repArea.setText(generateReport("daily")));
        monthly.addActionListener(e->repArea.setText(generateReport("monthly")));
        JPanel rbtn=new JPanel(); rbtn.add(daily); rbtn.add(monthly);
        repP.add(rbtn, BorderLayout.NORTH);
        repP.add(new JScrollPane(repArea), BorderLayout.CENTER);
        tabs.add("Reports", repP);

        d.getContentPane().add(tabs);
        d.setVisible(true);
    }

    private void repaintHomeGridAfterChange() { imageManager.clearCache(); rebuildHomeGrid(); }

    /* ====================== ANALYTICS ====================== */
    private List<Order> ordersForPeriod(String period) {
        LocalDate now=LocalDate.now();
        return store.orders.values().stream()
                .filter(o->!"CANCELLED".equals(o.status))
                .filter(o->{
                    LocalDate dt=o.createdAt.toLocalDate();
                    return switch (period) {
                        case "daily" -> dt.equals(now);
                        case "monthly" -> dt.getMonth()==now.getMonth() && dt.getYear()==now.getYear();
                        default -> true;
                    };
                }).collect(Collectors.toList());
    }

    private String generateReport(String period) {
        List<Order> list=ordersForPeriod(period);
        double revenue=list.stream().mapToDouble(o->o.total).sum();
        int orders=list.size();
        int guests=orders;

        Map<Integer,Long> byHour=new TreeMap<>();
        for (Order o : list) byHour.merge(o.createdAt.getHour(), 1L, Long::sum);
        String peak=byHour.isEmpty() ? "-" :
                String.format("%02d:00 (%d orders)",
                        byHour.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey(),
                        byHour.values().stream().max(Long::compare).get());

        Map<String,Integer> dishQty=new HashMap<>();
        for (Order o : list) for (OrderItem it : o.items) dishQty.merge(it.name, it.qty, Integer::sum);
        List<Map.Entry<String,Integer>> top=dishQty.entrySet().stream()
                .sorted((a,b)->Integer.compare(b.getValue(), a.getValue())).limit(5).toList();

        Map<String,Double> catRev=new HashMap<>();
        for (Order o : list) for (OrderItem it : o.items) {
            Dish d=store.dishes.get(it.dishId);
            String cat=(d==null)?"Unknown":d.category;
            catRev.merge(cat, it.unitPrice*it.qty, Double::sum);
        }
        double catTot=catRev.values().stream().mapToDouble(Double::doubleValue).sum();

        Map<String,Double> payRev=new HashMap<>();
        Map<String,Integer> payCnt=new HashMap<>();
        for (Order o : list) { payRev.merge(o.paymentMethod, o.total, Double::sum); payCnt.merge(o.paymentMethod, 1, Integer::sum); }

        LocalDate now=LocalDate.now();
        String header = switch (period) {
            case "daily" -> "DAILY ANALYTICS — " + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            case "monthly" -> "MONTHLY ANALYTICS — " + now.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + now.getYear();
            default -> "ANALYTICS";
        };

        StringBuilder sb=new StringBuilder();
        sb.append(header).append("\n");
        sb.append("Orders: ").append(orders).append("\n");
        sb.append(String.format("Revenue: %.2f BDT\n", revenue));
        sb.append("Guests (≈ orders): ").append(guests).append("\n");
        sb.append("Peak Hour: ").append(peak).append("\n\n");

        sb.append("Top Dishes (qty):\n");
        if (top.isEmpty()) sb.append("  - none -\n");
        else for (var e : top) sb.append("  • ").append(e.getKey()).append(" — ").append(e.getValue()).append("\n");

        sb.append("\nCategory Revenue Share:\n");
        if (catRev.isEmpty()) sb.append("  - none -\n");
        else for (var e : catRev.entrySet())
            sb.append(String.format("  • %s — %.2f BDT (%.1f%%)\n", e.getKey(), e.getValue(), catTot==0?0:e.getValue()*100.0/catTot));

        sb.append("\nPayment Methods:\n");
        if (payCnt.isEmpty()) sb.append("  - none -\n");
        else for (var k : payCnt.keySet())
            sb.append(String.format("  • %s — %d orders, %.2f BDT\n", k, payCnt.get(k), payRev.getOrDefault(k,0.0)));

        return sb.toString();
    }

    /* ====================== TABLE/RESERVATION HELPERS ====================== */
    private void maybeCompleteSeatedReservationIfNoActiveOrders(String tableLabel) {
        if (tableLabel==null) return;
        if (!hasActiveOrders(tableLabel)) {
            String tn = extractTableNumber(tableLabel);
            LocalDate today = LocalDate.now();
            for (Reservation r : store.reservations.values()) {
                if (r.tableNumber.equals(tn) && "SEATED".equals(r.status) && r.dateTime.toLocalDate().equals(today)) {
                    r.status = "DONE";
                }
            }
        }
    }

    private boolean hasActiveOrders(String tableLabel) {
        for (Order o : store.orders.values()) {
            if (tableLabel.equals(o.table) && !"SERVED".equals(o.status) && !"CANCELLED".equals(o.status)) return true;
        }
        return false;
    }

    private String extractTableNumber(String tableLabel) {
        return tableLabel.startsWith("Table ") ? tableLabel.substring(6).trim() : tableLabel.trim();
    }

    private void updateTotal() {
        double total=0; for (int i=0;i<cartModel.size();i++) total+=cartModel.get(i).unitPrice * cartModel.get(i).qty;
        totalLabel.setText(String.format("Total: %.2f BDT", total));
    }
    private String generateRandomCustomerId() { return "C"+(100000 + new Random().nextInt(900000)); }

    private void updateTableStatusAfterOrder(String table) {
        recomputeTableStatuses();
        refreshTableLabels();
    }

    private void markTableReservedNow(String tableNo) {
        String key="Table "+tableNo;
        if (tableStatus.containsKey(key)) {
            tableStatus.put(key, "OCCUPIED");
            refreshTableLabels();
        }
    }

    private boolean isTableBlockedByReservation(String tableLabel) {
        if (tableLabel==null) return false;
        String tn = extractTableNumber(tableLabel);
        LocalDate today = LocalDate.now();
        for (Reservation r : store.reservations.values()) {
            if (r.tableNumber.equals(tn) && r.dateTime.toLocalDate().equals(today)) {
                if ("BOOKED".equals(r.status)) return true;
            }
        }
        return false;
    }

    /** Rule:
     *  1) Active order (not SERVED/CANCELLED) → OCCUPIED
     *  2) Else BOOKED reservation today → OCCUPIED
     *  3) SEATED without active order → FREE (when served, reservation -> DONE)
     */
    private void recomputeTableStatuses() {
        for (String t : tableStatus.keySet()) tableStatus.put(t, "FREE");

        Set<String> activeTables = new HashSet<>();
        for (Order o : store.orders.values()) {
            if (o.table!=null && !"SERVED".equals(o.status) && !"CANCELLED".equals(o.status)) {
                tableStatus.put(o.table, "OCCUPIED");
                activeTables.add(o.table);
            }
        }

        LocalDate today=LocalDate.now();
        for (Reservation r : store.reservations.values()) {
            String key="Table "+r.tableNumber;
            if (r.dateTime.toLocalDate().equals(today)) {
                if ("BOOKED".equals(r.status) && !activeTables.contains(key)) {
                    tableStatus.put(key, "OCCUPIED");
                }
            }
        }

        tableStatusPanel.setText(getTableStatusSummary());
    }

    private void refreshTableLabels() {
        tableStatusPanel.setText(getTableStatusSummary());
        for (var e : tableLabels.entrySet()) e.getValue().setText(e.getKey()+": "+tableStatus.getOrDefault(e.getKey(),"FREE"));
    }

    private String getTableStatusSummary() {
        long free=tableStatus.values().stream().filter("FREE"::equals).count();
        return String.format("Tables - Free: %d  Occupied: %d", free, tableStatus.size()-free);
    }

    /** Fullscreen overlay on startup */
    private void showWelcomeOverlay() {
        JWindow splash = new JWindow();
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        Rectangle bounds = ge.getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        splash.setBounds(bounds);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Color.DARK_GRAY);

        JLabel line1 = new JLabel("Welcome To");
        line1.setForeground(Color.WHITE);
        line1.setFont(new Font("Serif", Font.BOLD, 54));

        JLabel line2 = new JLabel("SHIRIR TOLE BIRIR DOKAN");
        line2.setForeground(Color.WHITE);
        line2.setFont(new Font("Serif", Font.BOLD, 64));

        JLabel hint = new JLabel("Click anywhere");
        hint.setForeground(Color.LIGHT_GRAY);
        hint.setFont(new Font("SansSerif", Font.PLAIN, 20));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx=0; gbc.gridy=0; gbc.insets=new Insets(0,0,10,0);
        panel.add(line1, gbc);
        gbc.gridy=1; gbc.insets=new Insets(0,0,20,0);
        panel.add(line2, gbc);
        gbc.gridy=2; gbc.insets=new Insets(0,0,0,0);
        panel.add(hint, gbc);

        splash.setContentPane(panel);
        panel.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { splash.setVisible(false); splash.dispose(); } });
        splash.setVisible(true);
    }

    private Image generatePlaceholderImage(String title, String category) {
        int w=440,h=260;
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();
        try {
            float hue=(Math.abs(title.hashCode())%360)/360f;
            Color bg=Color.getHSBColor(hue, 0.25f, 1f);
            g.setColor(bg); g.fillRect(0,0,w,h);
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.BOLD, 30));
            drawCenteredString(g, title, new Rectangle(0,40,w,60));
            g.setFont(new Font("SansSerif", Font.PLAIN, 18));
            drawCenteredString(g, String.format("%.2f BDT", store.dishes.values().stream().filter(d->d.name.equals(title)).findFirst().map(d->d.price).orElse(0.0)), new Rectangle(0,110,w,40));
        } finally { g.dispose(); }
        return img;
    }
    private void drawCenteredString(Graphics2D g, String text, Rectangle rect) {
        FontMetrics fm=g.getFontMetrics();
        int x=rect.x+(rect.width-fm.stringWidth(text))/2;
        int y=rect.y+((rect.height-fm.getHeight())/2)+fm.getAscent();
        g.drawString(text, x, y);
    }

    /* ====================== RENDERERS / IMAGES ====================== */
    static class CartItemRenderer extends JLabel implements ListCellRenderer<OrderItem> {
        CartItemRenderer(){ setOpaque(true); setBorder(new EmptyBorder(4,4,4,4)); }
        public Component getListCellRendererComponent(JList<? extends OrderItem> list, OrderItem v, int index, boolean isSelected, boolean cellHasFocus) {
            setText(v.toString()); setBackground(isSelected?Color.LIGHT_GRAY:Color.WHITE); return this;
        }
    }

    static class ImageManager {
        static final String DEFAULT_DIR="images";
        private final Map<String, Image> cache=new HashMap<>();

        Image getDishImage(RestaurantFull app, Dish d, int w, int h) {
            String key=d.id+":"+w+"x"+h+":"+(d.imagePath==null?"":d.imagePath);
            if (cache.containsKey(key)) return cache.get(key);

            Image img=null;
            try {
                String path=(d.imagePath!=null && !d.imagePath.isEmpty()) ? d.imagePath : DEFAULT_DIR+File.separator+d.id+".jpg";
                File f=new File(path);
                if (f.exists()) {
                    BufferedImage src= ImageIO.read(f);
                    if (src!=null) img=src.getScaledInstance(w, h, Image.SCALE_SMOOTH);
                }
            } catch (Exception ignore) { }

            if (img==null) img=app.generatePlaceholderImage(d.name, d.category).getScaledInstance(w, h, Image.SCALE_SMOOTH);
            cache.put(key, img);
            return img;
        }
        void clearCache() { cache.clear(); }
    }

    /* ====================== UTIL ====================== */
    private static double round2(double v){ return Math.round(v*100.0)/100.0; }

    private static String randomBanglaName() {
        String[] names = {
                "Emon","Rumon","Sumon","Karim","Peyara Begum",
                "kacha mia","Ishmam","Tarek","Kalam","Shuvo",
                "Niloy","Seam","Rayhan","Rofik","Jobbar"
        };
        return names[new Random().nextInt(names.length)];
    }

    /* ====================== MAIN ====================== */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(()->{
            RestaurantFull app=new RestaurantFull();
            app.setVisible(true);
        });
    }
}

/* ============== WrapLayout (for wrapping card grid) ============== */
class WrapLayout extends FlowLayout {
    public WrapLayout(){ super(); }
    public WrapLayout(int align){ super(align); }
    public WrapLayout(int align, int hgap, int vgap){ super(align, hgap, vgap); }

    @Override public Dimension preferredLayoutSize(Container target){ return layoutSize(target, true); }
    @Override public Dimension minimumLayoutSize(Container target){ Dimension m=layoutSize(target, false); m.width-=(getHgap()+1); return m; }

    private Dimension layoutSize(Container target, boolean preferred) {
        synchronized (target.getTreeLock()) {
            int targetWidth=target.getSize().width; if (targetWidth==0) targetWidth=Integer.MAX_VALUE;
            int hgap=getHgap(), vgap=getVgap();
            Insets insets=target.getInsets();
            int horizontalInsetsAndGap=insets.left+insets.right+(hgap*2);
            int maxWidth=targetWidth-horizontalInsetsAndGap;

            Dimension dim=new Dimension(0,0);
            int rowWidth=0, rowHeight=0;

            int nmembers=target.getComponentCount();
            for (int i=0;i<nmembers;i++) {
                Component m=target.getComponent(i);
                if (!m.isVisible()) continue;
                Dimension d=preferred?m.getPreferredSize():m.getMinimumSize();

                if (rowWidth + d.width > maxWidth) {
                    addRow(dim, rowWidth, rowHeight);
                    rowWidth=0; rowHeight=0;
                }
                if (rowWidth!=0) rowWidth+=hgap;
                rowWidth+=d.width; rowHeight=Math.max(rowHeight, d.height);
            }
            addRow(dim, rowWidth, rowHeight);

            dim.width+=horizontalInsetsAndGap;
            dim.height+=insets.top+insets.bottom+vgap*2;

            Container scrollPane=SwingUtilities.getAncestorOfClass(JScrollPane.class, target);
            if (scrollPane!=null) dim.width-=(hgap+1);
            return dim;
        }
    }

    private void addRow(Dimension dim, int rowWidth, int rowHeight) {
        dim.width=Math.max(dim.width, rowWidth);
        if (dim.height>0) dim.height+=getVgap();
        dim.height+=rowHeight;
    }
}



